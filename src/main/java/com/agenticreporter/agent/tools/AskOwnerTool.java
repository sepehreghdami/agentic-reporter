package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.OwnerQuestion;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Asks the owner back and ends the loop. If the model calls it together with another tool, Spring AI continues the loop. The
 * run remembers the question, so the owner gets it in any case.
 */
@Component
class AskOwnerTool implements AgentTools {

    record Input(@ToolParam(description = "One question, in the owner's language") String question,
                 @ToolParam(description = "Two to four answers to choose from") List<String> options) implements ToolInput {
    }

    private final List<ToolCallback> tools;

    AskOwnerTool(ToolFactory factory) {
        this.tools = List.of(factory.lastTool("ask_owner", "One question to the owner with two to four options. Ends the run; the owner's choice starts the next one.",
                Input.class, (input, run) -> {
                    if (input.question() == null || input.question().isBlank() || input.options() == null || input.options().size() < 2 || input.options().size() > 4) {
                        throw new ReportException(ReportError.INVALID_INPUT, "ask_owner needs a question and two to four options");
                    }
                    run.askOwner(new OwnerQuestion(input.question(), List.copyOf(input.options())));
                    return new ToolOutput.Reply(Map.of("asked", true));
                }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
