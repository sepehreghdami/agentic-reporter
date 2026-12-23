package com.agenticreporter.agent;

import com.agenticreporter.identity.AccessScope;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Calls a tool without a model. The checks, the steps and the stored results are the same. */
@Component
public class ReadyReports {

    private final ToolSet toolSet;

    ReadyReports(ToolSet toolSet) {
        this.toolSet = toolSet;
    }

    /** @return false if this user may not use the tool */
    public boolean mayUse(String tool, AccessScope scope) {
        return find(tool, scope).isPresent();
    }

    /** The results are in the run afterwards. If the tool fails, there are none. */
    public void call(String tool, String arguments, Run run) {
        find(tool, run.scope()).orElseThrow().call(arguments, new ToolContext(run.asToolContext()));
    }

    private Optional<ToolCallback> find(String tool, AccessScope scope) {
        return toolSet.toolsFor(scope, false).stream().filter(callback -> callback.getToolDefinition().name().equals(tool)).findFirst();
    }
}
