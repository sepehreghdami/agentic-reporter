package com.agenticreporter.agent;

import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.results.StoredResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the model sees of a stored result: its size, its columns, the first rows and the notes (docs/ARCHITECTURE.md, "Results"). */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
record ModelView(String resultId, String label, int rows, List<String> columns, List<List<Object>> data, String notShown, List<String> notes) {

    private static final int MAX_ROWS = 20;
    private static final int MAX_CHARACTERS = 12_000;
    private static final int MAX_CELL = 200;

    static ModelView of(StoredResult result, CalendarSystem calendar, List<String> notes) {
        List<List<Object>> visible = new ArrayList<>();
        int characters = 0;
        for (List<Object> row : result.rows()) {
            List<Object> cells = new ArrayList<>(row.size());
            for (int i = 0; i < row.size(); i++) {
                Object cell = cell(row.get(i), result.columns().get(i).kind(), calendar);
                characters += String.valueOf(cell).length();
                cells.add(cell);
            }
            if (visible.size() == MAX_ROWS || characters > MAX_CHARACTERS && !visible.isEmpty()) {
                break;
            }
            visible.add(cells);
        }
        int hidden = result.rows().size() - visible.size();
        return new ModelView(result.id(), result.label().name().toLowerCase(Locale.ROOT), result.rows().size(), result.columnNames(), visible, hidden == 0 ? null
                : hidden + " more rows are stored but not shown to you. Use SQL or a report for any total, average, ranking or maximum.", notes);
    }

    /** In a business with another calendar a date also stands in this calendar, because a model converts dates badly. */
    private static Object cell(Object value, ColumnKind kind, CalendarSystem calendar) {
        if (!(value instanceof String text)) {
            return value;
        }
        if (kind == ColumnKind.DATE && calendar != CalendarSystem.GREGORIAN) {
            try {
                return text + " (" + calendar.format(LocalDate.parse(text), "d MMMM yyyy", Locale.ENGLISH) + ")";
            } catch (DateTimeParseException e) {
                return text;
            }
        }
        return text.length() > MAX_CELL ? text.substring(0, MAX_CELL) + "…" : text;
    }
}
