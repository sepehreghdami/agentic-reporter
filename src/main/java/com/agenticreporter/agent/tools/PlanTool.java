package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.reports.Choice;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** Shows the owner what the assistant is going to do. The plan is stored as the input of this step, and the page reads it there. */
@Component
class PlanTool implements AgentTools {

    private static final List<String> STATES = List.of("pending", "in_progress", "done", "dropped");
    private static final int MAX_STEPS = 12;

    record Step(@ToolParam(description = "A short step in the owner's language") String text,
                @ToolParam(description = "pending, in_progress, done or dropped") String status) {
    }

    record Input(@ToolParam(description = "The whole plan, also the steps that are done") List<Step> steps) implements ToolInput {
    }

    private final List<ToolCallback> tools;

    PlanTool(ToolFactory factory) {
        this.tools = List.of(factory.tool("update_plan", "The plan that the owner sees. Send it again whenever it changes.", Input.class, (input, run) -> {
            if (input.steps() == null || input.steps().isEmpty() || input.steps().size() > MAX_STEPS) {
                throw new ReportException(ReportError.INVALID_INPUT, "A plan has 1 to %d steps".formatted(MAX_STEPS));
            }
            for (Step step : input.steps()) {
                if (step.text() == null || Choice.of(STATES, "status", step.status()) == null) {
                    throw new ReportException(ReportError.INVALID_INPUT, "Every step needs a text and a status");
                }
            }
            run.markPlanned();
            return new ToolOutput.Reply(Map.of("ok", true));
        }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
