package com.agenticreporter.agent;

import com.agenticreporter.identity.AccessScope;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;

/** Some tools of the assistant. Every bean of this type is found by the {@link ToolSet}. */
public interface AgentTools {

    List<ToolCallback> tools();

    /** Tools that a user may not use are not in the list at all. */
    default boolean areFor(AccessScope scope, boolean sqlOn) {
        return true;
    }
}
