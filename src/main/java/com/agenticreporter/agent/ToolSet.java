package com.agenticreporter.agent;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/** All tools of the assistant. */
@Component
class ToolSet {

    private final List<AgentTools> groups;

    ToolSet(List<AgentTools> groups) {
        this.groups = groups;
    }

    /** Always in the same order: the provider charges little for a list of tools that it has just seen. */
    List<ToolCallback> toolsFor(Run run) {
        return groups.stream().filter(group -> group.areFor(run)).flatMap(group -> group.tools().stream())
                .sorted(Comparator.comparing((ToolCallback tool) -> tool.getToolDefinition().name())).toList();
    }
}
