package com.agenticreporter.agent;

import org.springframework.ai.tool.ToolCallback;

import java.util.List;

/** Some tools of the assistant. Every bean of this type is found by the {@link ToolSet}. */
public interface AgentTools {

    List<ToolCallback> tools();

    /** Tools that a run may not use are not in its list at all. */
    default boolean areFor(Run run) {
        return true;
    }
}
