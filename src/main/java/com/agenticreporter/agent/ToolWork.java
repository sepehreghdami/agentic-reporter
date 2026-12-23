package com.agenticreporter.agent;

/**
 * What a tool does. A wrong input or a problem that the model can solve is a
 * {@link com.agenticreporter.reports.ReportException}; its message goes to the model.
 */
@FunctionalInterface
public interface ToolWork<I extends ToolInput> {

    ToolOutput run(I input, Run run);
}
