package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/** Models calculate badly and nobody could check it. So Java calculates, with cells of stored results. */
@Component
class CalculateTool implements AgentTools {

    record Input(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step calculates") String purpose,
                 @ToolParam(description = "Such as (r1.sales[1] - r1.sales[2]) / r1.sales[2] * 100 or sum(r2.sales)") String expression) implements ToolInput {
    }

    private final List<ToolCallback> tools;

    CalculateTool(ToolFactory factory) {
        this.tools = List.of(factory.tool("calculate", """
                Arithmetic with cells of results. Rows count from 1. Functions over a column use all stored rows, also those you do not see: \
                sum, avg, min, max, count; also round and abs.""", Input.class, (input, run) -> {
            Calculator.Result result = Calculator.calculate(input.expression(), run.results());
            return new ToolOutput.Calculated(result.value(), result.label());
        }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
