package com.agenticreporter.agent;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.stereotype.Component;

/**
 * A model can write the name of a tool that is not in its list. Spring AI would end the run with an exception. This resolver
 * answers with an error instead, and the model can go on. It knows no real tool, so a tool that was left out on purpose,
 * such as the one for costs, stays out of reach.
 */
@Component
class UnknownToolResolver implements ToolCallbackResolver {

    private final ToolGate gate;

    UnknownToolResolver(ToolGate gate) {
        this.gate = gate;
    }

    @Override
    public ToolCallback resolve(String name) {
        return new UnknownTool(name, gate);
    }

    private record UnknownTool(String name, ToolGate gate) implements ToolCallback {

        @Override
        public ToolDefinition getToolDefinition() {
            return ToolDefinition.builder().name(name).description("unknown").inputSchema("{}").build();
        }

        @Override
        public String call(String arguments) {
            throw new IllegalStateException("A tool of the assistant needs a run");
        }

        @Override
        public String call(String arguments, ToolContext context) {
            return gate.unknownTool(Run.from(context), name);
        }
    }
}
