package com.agenticreporter.agent;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.stereotype.Component;

/** Makes the tools. Their input is a record, and every call goes through the {@link ToolGate}. */
@Component
public class ToolFactory {

    private final ToolGate gate;

    ToolFactory(ToolGate gate) {
        this.gate = gate;
    }

    /** A tool that reads business data. When the budget is nearly used, it refuses and asks for the answer. */
    public <I extends ToolInput> ToolCallback dataTool(String name, String description, Class<I> input, ToolWork<I> work) {
        return new GatedTool<>(name, description, input, true, false, work, gate);
    }

    /** A tool that works with what is already there. */
    public <I extends ToolInput> ToolCallback tool(String name, String description, Class<I> input, ToolWork<I> work) {
        return new GatedTool<>(name, description, input, false, false, work, gate);
    }

    /** A tool that ends the loop. */
    public <I extends ToolInput> ToolCallback lastTool(String name, String description, Class<I> input, ToolWork<I> work) {
        return new GatedTool<>(name, description, input, false, true, work, gate);
    }

    private record GatedTool<I extends ToolInput>(ToolDefinition definition, ToolMetadata metadata, Class<I> input, boolean readsData, ToolWork<I> work, ToolGate gate)
            implements ToolCallback {

        GatedTool(String name, String description, Class<I> input, boolean readsData, boolean last, ToolWork<I> work, ToolGate gate) {
            this(ToolDefinition.builder().name(name).description(description).inputSchema(ToolSchema.of(input)).build(),
                    ToolMetadata.builder().returnDirect(last).build(), input, readsData, work, gate);
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return definition;
        }

        @Override
        public ToolMetadata getToolMetadata() {
            return metadata;
        }

        @Override
        public String call(String arguments) {
            throw new IllegalStateException("A tool of the assistant needs a run");
        }

        @Override
        public String call(String arguments, ToolContext context) {
            return gate.call(Run.from(context), definition.name(), readsData, arguments, input, work);
        }
    }
}
