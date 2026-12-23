package com.agenticreporter.reports;

import java.util.ArrayList;
import java.util.List;

/**
 * The result of a report or of a query of the model.
 *
 * @param complete false if there are more rows than these
 * @param notes    what the reader should know about these figures
 */
public record QueryResult(Label label, List<Column> columns, List<List<Object>> rows, boolean complete, List<String> notes) {

    public QueryResult withNotes(List<String> more) {
        List<String> all = new ArrayList<>(notes);
        all.addAll(more);
        return new QueryResult(label, columns, rows, complete, List.copyOf(all));
    }

    /** The position of a column, or -1. */
    public int indexOf(String column) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).name().equals(column)) {
                return i;
            }
        }
        return -1;
    }
}
