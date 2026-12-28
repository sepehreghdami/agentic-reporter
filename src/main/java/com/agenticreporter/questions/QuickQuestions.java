package com.agenticreporter.questions;

import com.agenticreporter.agent.Budget;
import com.agenticreporter.agent.BudgetProperties;
import com.agenticreporter.agent.DatesTable;
import com.agenticreporter.agent.ReadyReports;
import com.agenticreporter.agent.Run;
import com.agenticreporter.answer.Answer;
import com.agenticreporter.answer.AnswerText;
import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.Period;
import com.agenticreporter.reports.DataTime;
import com.agenticreporter.results.StoredResult;
import org.springframework.context.MessageSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The most common questions without a model (docs/ARCHITECTURE.md, "Quick questions"): Java finds the dates, calls the report and fills in a
 * prepared sentence. Only exactly the same words count, because "sales yesterday in North" is another question.
 */
@Component
class QuickQuestions {

    /**
     * @param arguments the input of the tool. "period" and "compare" hold words of the dates table; Java replaces them with
     *                  days. "chart" is the input of a chart, or missing
     */
    record QuickQuestion(long id, Locale locale, String label, List<String> wordings, String tool, ObjectNode arguments, String sentence) {
    }

    record Reply(Answer answer, String draft) {
    }

    private static final String ONE_WEEK_EARLIER = "one week earlier";

    private final JdbcClient database;
    private final ReadyReports reports;
    private final DataTime dataTime;
    private final BudgetProperties budget;
    private final MessageSource texts;
    private final JsonMapper json;

    QuickQuestions(JdbcClient database, ReadyReports reports, DataTime dataTime, BudgetProperties budget, MessageSource texts, JsonMapper json) {
        this.database = database;
        this.reports = reports;
        this.dataTime = dataTime;
        this.budget = budget;
        this.texts = texts;
        this.json = json;
    }

    /** The buttons for a user, in the language of the business. */
    List<QuickQuestion> buttons(AccessScope scope) {
        return all().stream().filter(quick -> quick.locale().getLanguage().equals(scope.business().locale().getLanguage()) && reports.mayUse(quick.tool(), scope)).toList();
    }

    Optional<QuickQuestion> find(String text, AccessScope scope) {
        String wanted = QuestionText.normalize(text);
        return all().stream()
                .filter(quick -> QuestionText.normalize(quick.label()).equals(wanted) || quick.wordings().stream().map(QuestionText::normalize).anyMatch(wanted::equals))
                .filter(quick -> reports.mayUse(quick.tool(), scope)).findFirst();
    }

    /** @return empty if the report failed */
    Optional<Reply> answer(QuickQuestion quick, UUID runId, AccessScope scope) {
        LocalDate today = dataTime.today(scope.business());
        Run run = new Run(runId, scope, quick.label(), today, false, new Budget(budget), () -> true);
        ObjectNode input = quick.arguments().deepCopy();
        JsonNode chart = input.remove("chart");
        Period period = putDays(input, quick, scope.business(), today);

        reports.call(quick.tool(), json.writeValueAsString(input), run);
        StoredResult result = run.results().get("r1");
        if (result == null) {
            return Optional.empty();
        }
        String sentence = result.rows().isEmpty() ? texts.getMessage("quick.no-data", null, quick.locale()) : quick.sentence();
        if (chart != null && result.rows().size() > 1) {
            reports.call("show_chart", json.writeValueAsString(((ObjectNode) chart).put("purpose", quick.label()).put("title", quick.label()).put("result_id", "r1")), run);
        }
        String text = new Sentence(quick.locale(), scope.business(), texts).fill(sentence, result, period);
        return Optional.of(new Reply(Answer.of(runId, AnswerKind.ANSWER, run.label(), AnswerText.toBlocks(text, run.results(), run.charts())), text));
    }

    private static Period putDays(ObjectNode input, QuickQuestion quick, BusinessProfile business, LocalDate today) {
        DatesTable dates = DatesTable.of(business, today);
        String words = input.remove("period").asString();
        Period period = dates.periodFor(words).orElseThrow(() -> new IllegalStateException("The dates table has no row " + words));
        input.put("purpose", quick.label()).put("from", period.from().toString()).put("to", period.to().toString());
        JsonNode compare = input.remove("compare");
        if (compare != null) {
            Optional<Period> before = compare.asString().equals(ONE_WEEK_EARLIER)
                    ? Optional.of(new Period(period.from().minusWeeks(1), period.to().minusWeeks(1))) : dates.periodFor(compare.asString());
            before.ifPresent(other -> input.put("compare_from", other.from().toString()).put("compare_to", other.to().toString()));
        }
        return period;
    }

    private List<QuickQuestion> all() {
        return database.sql("SELECT * FROM quick_question WHERE active ORDER BY sort_no, id")
                .query((row, n) -> new QuickQuestion(row.getLong("id"), Locale.forLanguageTag(row.getString("locale")), row.getString("label"),
                        json.readValue(row.getString("wordings"), new TypeReference<List<String>>() { }), row.getString("tool"),
                        (ObjectNode) json.readTree(row.getString("arguments")), row.getString("sentence"))).list();
    }
}
