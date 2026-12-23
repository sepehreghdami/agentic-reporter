package com.agenticreporter.answer;

import com.agenticreporter.results.ResultColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;

/** A part of an answer. A web page, a mobile app or a messenger bot can draw the same blocks in its own way. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Block.Text.class, name = "text"),
        @JsonSubTypes.Type(value = Block.Table.class, name = "table"),
        @JsonSubTypes.Type(value = Block.Chart.class, name = "chart")})
@JsonInclude(JsonInclude.Include.NON_NULL)
public sealed interface Block {

    /** The words of the model, as plain Markdown without images, links and HTML. */
    record Text(String markdown) implements Block {
    }

    /** A stored result. The page loads the rows in pieces. */
    record Table(String resultId, String title, int rows, boolean complete, List<ResultColumn> columns) implements Block {
    }

    /**
     * The model chooses the type, the columns and the title. The data comes from the stored result.
     *
     * @param chart  bar, line or stacked_bar
     * @param series a column whose values divide the rows into several lines or colours, or null
     * @param data   rows with the values of x, all of y and the series, in this order
     */
    record Chart(String chartId, String chart, String title, ResultColumn x, List<ResultColumn> y, ResultColumn series, String unit,
                 List<List<Object>> data) implements Block {
    }
}
