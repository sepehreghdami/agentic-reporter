package com.agenticreporter.results;

import com.agenticreporter.reports.Label;

import java.util.List;

/**
 * The complete result of one step: r1, r2 and so on. The model sees only its beginning, the owner sees all of it.
 *
 * @param title    what the step looked at, in the language of the owner
 * @param rows     simple values only: numbers, texts, true or false, null. A date is a text such as 2026-12-21
 * @param complete false if the query had more rows than the limit allows
 */
public record StoredResult(String id, String title, Label label, List<ResultColumn> columns, List<List<Object>> rows, boolean complete) {

    /** The position of a column, or -1. */
    public int indexOf(String column) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).name().equalsIgnoreCase(column)) {
                return i;
            }
        }
        return -1;
    }

    public List<String> columnNames() {
        return columns.stream().map(ResultColumn::name).toList();
    }
}
