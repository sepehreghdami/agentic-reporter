package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.Run;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.answer.Block;
import com.agenticreporter.reports.Choice;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The model chooses what a chart shows. The values come from the stored result, so a chart cannot show other figures. */
@Component
class ChartTool implements AgentTools {

    private static final List<String> TYPES = List.of("bar", "line", "stacked_bar");
    private static final int MAX_POINTS = 500;

    record Input(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what the chart shows") String purpose,
                 @ToolParam(description = "The result with the data, such as r1") String resultId,
                 @ToolParam(description = "bar, line or stacked_bar") String type,
                 @ToolParam(description = "The column for the horizontal axis") String x,
                 @ToolParam(description = "One or more columns with numbers") List<String> y,
                 @ToolParam(required = false, description = "A column whose values divide the rows into several lines or colours") String series,
                 @ToolParam(description = "In the owner's language") String title) implements ToolInput {
    }

    private final List<ToolCallback> tools;

    ChartTool(ToolFactory factory) {
        this.tools = List.of(factory.tool("show_chart", "A chart from a stored result. Then write {{chart:c1}} in the answer.", Input.class, ChartTool::draw));
    }

    private static ToolOutput draw(Input input, Run run) {
        String type = Choice.of(TYPES, "type", input.type());
        StoredResult result = run.results().get(input.resultId());
        if (type == null || result == null || input.y() == null || input.y().isEmpty()) {
            throw invalid("A chart needs a type, an existing result and at least one column for y");
        }
        if (result.rows().isEmpty() || result.rows().size() > MAX_POINTS) {
            throw invalid("A chart needs 1 to %d rows. %s has %d".formatted(MAX_POINTS, result.id(), result.rows().size()));
        }
        int x = column(result, input.x());
        List<Integer> y = input.y().stream().map(name -> column(result, name)).toList();
        y.forEach(column -> checkNumbers(result, column));
        Integer series = input.series() == null || input.series().isBlank() ? null : column(result, input.series());
        List<List<Object>> data = result.rows().stream().map(row -> {
            List<Object> point = new ArrayList<>();
            point.add(row.get(x));
            y.forEach(column -> point.add(row.get(column)));
            if (series != null) {
                point.add(row.get(series));
            }
            return point;
        }).toList();
        List<ResultColumn> yColumns = y.stream().map(result.columns()::get).toList();
        boolean amounts = yColumns.stream().allMatch(column -> column.kind() == ColumnKind.AMOUNT);
        Block.Chart chart = new Block.Chart(run.nextChartId(), type, input.title(), result.columns().get(x), yColumns, series == null ? null : result.columns().get(series),
                amounts ? run.scope().business().amountUnit() : null, data);
        run.add(chart);
        return new ToolOutput.Reply(Map.of("chart_id", chart.chartId(), "points", data.size()));
    }

    private static int column(StoredResult result, String name) {
        int column = name == null ? -1 : result.indexOf(name);
        if (column < 0) {
            throw invalid("%s has no column %s. It has: %s".formatted(result.id(), name, String.join(", ", result.columnNames())));
        }
        return column;
    }

    private static void checkNumbers(StoredResult result, int column) {
        if (!result.rows().stream().map(row -> row.get(column)).filter(Objects::nonNull).allMatch(BigDecimal.class::isInstance)) {
            throw invalid("%s holds no numbers".formatted(result.columns().get(column).name()));
        }
    }

    private static ReportException invalid(String message) {
        return new ReportException(ReportError.INVALID_INPUT, message);
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
