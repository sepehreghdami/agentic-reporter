package com.agenticreporter.agent;

import com.agenticreporter.answer.Answer;
import com.agenticreporter.answer.AnswerText;
import com.agenticreporter.answer.Block;
import com.agenticreporter.answer.LanguageCheck;
import com.agenticreporter.answer.NumberCheck;
import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.conversation.Exchange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The assistant: one model with a guide, a list of tools and a loop around it (docs/ARCHITECTURE.md, "The agent loop").
 * This class prepares the loop and decides whether the text at its end may go to the owner. The way of one question:
 * <ol>
 *   <li><b>Context.</b> {@link Guide} (rules, views and definitions, the same for all businesses) and {@link Briefing} (this
 *       business, its names, the dates that "yesterday" or "last month" mean) become two system messages. The last
 *       exchanges of the conversation follow, then the question.</li>
 *   <li><b>Tools.</b> {@link ToolSet} gives only the tools that this user may use. A tool that is not allowed is not on the
 *       list, instead of being refused later.</li>
 *   <li><b>Loop.</b> Spring AI calls the model, runs the tools that it asks for, adds their results and calls it again, until
 *       the model writes a text. {@link BudgetAdvisor} sits inside the loop and counts every call of the model.
 *       {@link ToolGate} stands before every tool: budget, log, progress, stored results, errors that the model can read.</li>
 *   <li><b>Check.</b> {@link NumberCheck} looks for numbers that stand in no result, {@link LanguageCheck} for an answer in
 *       other letters than the question. If one of them finds something, the model gets one second chance. After that the
 *       owner sees only the tables.</li>
 * </ol>
 */
@Service
public class ReportAgent {

    /**
     * @param draft    the text with its placeholders
     * @param complete false if the run could not do all that it wanted, so this answer must not be used again
     */
    public record Result(Answer answer, String draft, boolean complete) {
    }

    /** What came out of the loop. The problem tells the model what to correct; it is null if the text is good. */
    private record Attempt(AssistantMessage message, String text, String problem) {
    }

    private static final Logger log = LoggerFactory.getLogger(ReportAgent.class);
    private static final int MOST_TABLES_WITHOUT_TEXT = 10;
    /** The model decides, because a Persian owner may write "forosh dirooz" and still want a Persian answer. */
    private static final String OTHER_SCRIPT = """
            The owner has not seen your answer. It is written in other letters than the question. If it is also in another language, \
            write the complete answer again in the language of the question, with the same figures and placeholders. Names stay as they are in the data. \
            Otherwise repeat it unchanged. Do not mention this message.""";

    private final ChatClient chatClient;
    private final ToolSet toolSet;
    private final Guide guide;
    private final Briefing briefing;
    private final AgentProperties properties;
    private final ModelHealth modelHealth;
    private final MessageSource texts;

    ReportAgent(ChatClient reportChatClient, ToolSet toolSet, Guide guide, Briefing briefing, AgentProperties properties, ModelHealth modelHealth, MessageSource texts) {
        this.chatClient = reportChatClient;
        this.toolSet = toolSet;
        this.guide = guide;
        this.briefing = briefing;
        this.properties = properties;
        this.modelHealth = modelHealth;
        this.texts = texts;
    }

    /**
     * Works on one question until there is an answer.
     *
     * @throws RunStopped       if the owner stops it or a limit is reached
     * @throws ModelUnavailable if the provider does not answer
     */
    public Result answer(Run run, List<Exchange> history) {
        run.evidence().addText(run.question());
        run.evidence().addKnown(properties.defaultPeriodDays());
        history.forEach(earlier -> run.evidence().addText(earlier.answer()));

        Attempt first = attempt(run, messages(run, history));
        if (run.ownerQuestion() != null) {
            return clarification(run);
        }
        if (first.problem() != null) {
            return secondChance(run, first, first.problem()).orElseGet(() -> tablesOnly(run));
        }
        if (!LanguageCheck.isInTheScriptOf(run.question(), first.text())) {
            return secondChance(run, first, OTHER_SCRIPT).orElseGet(() -> textAnswer(run, first.text()));      // right figures in the wrong language are still right
        }
        return textAnswer(run, first.text());
    }

    /** @return empty if the second answer cannot be shown either */
    private Optional<Result> secondChance(Run run, Attempt first, String problem) {
        log.info("The first answer of run {} cannot be shown: {}", run.id(), problem);
        List<Message> messages = new ArrayList<>(run.messages());               // with all steps and results
        if (first.message() != null) {
            messages.add(first.message());
        }
        messages.add(new UserMessage(problem));
        try {
            Attempt second = attempt(run, messages);
            if (run.ownerQuestion() != null) {
                return Optional.of(clarification(run));
            }
            if (second.problem() == null) {
                return Optional.of(textAnswer(run, second.text()));
            }
            log.warn("The second answer of run {} cannot be shown either: {}", run.id(), second.problem());
        } catch (RunStopped e) {
            if (e.reason() == RunStopped.Reason.CANCELLED) {
                throw e;
            }
        }
        return Optional.empty();
    }

    private Attempt attempt(Run run, List<Message> messages) {
        ChatResponse response = chatClient.prompt()
                .messages(messages)
                .toolCallbacks(toolSet.toolsFor(run.scope(), run.sqlOn()))
                .toolContext(run.asToolContext())                               // reaches the tools, never the model
                .advisors(new BudgetAdvisor(run, modelHealth))
                .call()
                .chatResponse();
        if (response == null || response.getResult() == null) {
            return new Attempt(null, null, "Your answer was empty. Write it now.");
        }
        AssistantMessage message = response.getResult().getOutput();
        String text = message.getText();
        if (response.hasFinishReasonCategory(FinishReasonCategory.FILTERED)) {
            return new Attempt(null, null, "Your answer was stopped. Answer the question about the figures of this business, or say that you cannot.");
        }
        if (response.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)) {
            return new Attempt(null, null, "Your answer was too long and was cut. Write a shorter one: the result first, then at most five facts.");
        }
        if (text == null || text.isBlank()) {
            return new Attempt(null, null, "Your answer was empty. Write it now.");
        }
        List<String> unknown = NumberCheck.unknownNumbers(text, run.evidence());
        return new Attempt(message, text, unknown.isEmpty() ? null : """
                The owner has not seen your answer. These numbers in it stand in no result that you have seen: %s. \
                Write the complete answer again. Take every number from a result, rounded correctly, or use calculate. Do not mention this message."""
                .formatted(String.join("; ", unknown.stream().map(number -> "\"" + number + "\"").toList())));
    }

    private List<Message> messages(Run run, List<Exchange> history) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(guide.fixedPart(run.sqlOn(), run.scope().seesCosts())));
        messages.add(new SystemMessage(briefing.of(run.scope(), run.today())));
        history.forEach(earlier -> {
            messages.add(new UserMessage(earlier.question()));
            messages.add(new AssistantMessage(earlier.answer()));
        });
        messages.add(new UserMessage(run.question()));
        return messages;
    }

    private static Result clarification(Run run) {
        OwnerQuestion question = run.ownerQuestion();
        return new Result(Answer.clarification(run.id(), question.question(), question.options()), question.question() + "\n" + String.join(" / ", question.options()), false);
    }

    private static Result textAnswer(Run run, String text) {
        AnswerKind kind = run.results().isEmpty() ? AnswerKind.MESSAGE : AnswerKind.ANSWER;
        return new Result(Answer.of(run.id(), kind, run.label(), AnswerText.toBlocks(text, run.results(), run.charts())), text, !run.isDisturbed());
    }

    /** A wrong number is worse than a dry answer. */
    private Result tablesOnly(Run run) {
        List<Block> tables = tables(run);
        String text = texts.getMessage(tables.isEmpty() ? "answer.none" : "answer.tables-only", null, run.scope().business().locale());
        List<Block> blocks = new ArrayList<>(List.of(new Block.Text(text)));
        blocks.addAll(tables);
        return new Result(Answer.of(run.id(), tables.isEmpty() ? AnswerKind.MESSAGE : AnswerKind.ANSWER, run.label(), blocks), text, false);
    }

    /** The tables that a run has found. If a run stops at a limit, the owner gets at least these. */
    public static List<Block> tables(Run run) {
        return run.results().values().stream().filter(result -> !result.columnNames().equals(List.of("value")))
                .limit(MOST_TABLES_WITHOUT_TEXT).<Block>map(AnswerText::table).toList();
    }
}
