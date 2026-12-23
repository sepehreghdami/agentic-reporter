package com.agenticreporter.agent;

import com.agenticreporter.reports.Label;
import com.agenticreporter.reports.QueryResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** What the work of a tool gives back to the gate. */
public sealed interface ToolOutput {

    /**
     * Rows from the database. The gate stores them completely and shows the model only the beginning.
     *
     * @param executed the SQL of the model as it really ran, or null for a ready-made report
     * @param periods  the periods of a ready-made report
     */
    record Figures(QueryResult result, String executed, List<UsedPeriod> periods) implements ToolOutput {
    }

    /** A number that a tool has calculated from other results. */
    record Calculated(BigDecimal value, Label label) implements ToolOutput {
    }

    /** A few words or values that are not stored. */
    record Reply(Map<String, Object> content) implements ToolOutput {
    }
}
