package com.agenticreporter.reports;

/**
 * A figure of a grouped report.
 *
 * @param sql      how it is computed over the rows of a group
 * @param kind     AMOUNT, NUMBER or PERCENT
 * @param zeroIfNone true if "no rows" means zero. An average of nothing is not zero but unknown
 */
public record Measure(String name, String sql, ColumnKind kind, boolean zeroIfNone) {

    public static Measure total(String name, String sql, ColumnKind kind) {
        return new Measure(name, sql, kind, true);
    }

    public static Measure ratio(String name, String sql, ColumnKind kind) {
        return new Measure(name, sql, kind, false);
    }
}
