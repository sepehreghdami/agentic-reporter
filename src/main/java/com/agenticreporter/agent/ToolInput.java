package com.agenticreporter.agent;

/** The input of a tool. The names of its parameters are written with underscores: compareFrom becomes compare_from. */
public interface ToolInput {

    /** One sentence for the owner about what this step looks at. They see it as progress. */
    default String purpose() {
        return null;
    }
}
