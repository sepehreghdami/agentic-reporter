package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Choice;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.reports.SortDirection;
import com.agenticreporter.sql.ViewCatalog;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Takes the place of run_sql while the switch is off: the model fills in fixed parameters, and Java writes the SQL. The query
 * then goes the same way through the guard and the lock.
 */
@Component
class QueryDataTool implements AgentTools {

    private static final List<String> FUNCTIONS = List.of("sum", "count", "count_distinct", "avg", "min", "max");
    private static final List<String> OPERATORS = List.of("=", "!=", "<", "<=", ">", ">=", "in");
    private static final int MAX_LIMIT = 1_000;

    record Measure(@ToolParam(description = "sum, count, count_distinct, avg, min or max") String function, String column) {
    }

    record Condition(String column, @ToolParam(description = "=, !=, <, <=, >, >= or in") String operator,
                     @ToolParam(description = "A text, a number, a date such as 2026-12-21, or a list of them for in") Object value) {
    }

    record Input(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
                 @ToolParam(description = "The view to read") String view,
                 List<Measure> measures,
                 @ToolParam(required = false) List<Condition> filters,
                 @ToolParam(required = false, description = "Columns") List<String> groupBy,
                 @ToolParam(required = false, description = "A column of group_by, or a measure written as function_column, such as sum_net") String orderBy,
                 @ToolParam(required = false, description = "asc or desc") String direction,
                 @ToolParam(required = false) Integer limit) implements ToolInput {
    }

    private final ViewCatalog views;
    private final List<ToolCallback> tools;

    QueryDataTool(ToolFactory factory, FreeQueries queries, ViewCatalog views) {
        this.views = views;
        this.tools = List.of(factory.dataTool("query_data", "Figures from one view: choose measures, filters and groups.", Input.class,
                (input, run) -> queries.run(toSql(input), run)));
    }

    String toSql(Input input) {
        String view = required(Choice.of(views.views().keySet(), "view", input.view()), "view");
        List<String> columns = views.views().get(view);
        if (input.measures() == null || input.measures().isEmpty()) {
            throw invalid("query_data needs at least one measure");
        }
        List<String> groups = orEmpty(input.groupBy()).stream().map(column -> column(columns, column)).toList();
        List<String> selected = new ArrayList<>(groups);
        List<String> names = new ArrayList<>(groups);
        for (Measure measure : input.measures()) {
            String function = required(Choice.of(FUNCTIONS, "function", measure.function()), "function");
            String column = column(columns, measure.column());
            String name = function + "_" + column;
            names.add(name);
            selected.add((function.equals("count_distinct") ? "count(DISTINCT " + column + ")" : function + "(" + column + ")") + " AS " + name);
        }
        StringBuilder sql = new StringBuilder("SELECT ").append(String.join(", ", selected)).append(" FROM ").append(view);
        if (!orEmpty(input.filters()).isEmpty()) {
            sql.append(" WHERE ").append(input.filters().stream().map(filter -> condition(columns, filter)).collect(Collectors.joining(" AND ")));
        }
        if (!groups.isEmpty()) {
            sql.append(" GROUP BY ").append(String.join(", ", groups));
        }
        String orderBy = Choice.of(names, "order_by", input.orderBy());
        if (orderBy != null) {
            sql.append(" ORDER BY ").append(orderBy).append(Choice.of(SortDirection.class, "direction", input.direction()) == SortDirection.DESC ? " DESC NULLS LAST" : " ASC");
        }
        int limit = input.limit() == null ? MAX_LIMIT : input.limit();
        if (limit < 1 || limit > MAX_LIMIT) {
            throw invalid("limit is a number from 1 to " + MAX_LIMIT);
        }
        return sql.append(" LIMIT ").append(limit).toString();
    }

    private static String condition(List<String> columns, Condition condition) {
        String column = column(columns, condition.column());
        String operator = required(Choice.of(OPERATORS, "operator", condition.operator()), "operator");
        if (operator.equals("in")) {
            if (!(condition.value() instanceof Collection<?> values) || values.isEmpty()) {
                throw invalid("The operator in needs a list of values");
            }
            return column + " IN (" + values.stream().map(QueryDataTool::literal).collect(Collectors.joining(", ")) + ")";
        }
        return column + " " + operator.replace("!=", "<>") + " " + literal(condition.value());
    }

    /** The guard refuses a backslash, so doubling the quotes is enough here. */
    private static String literal(Object value) {
        return switch (value) {
            case Boolean truth -> truth.toString();
            case Number number -> new BigDecimal(number.toString()).toPlainString();
            case String text -> "'" + text.replace("'", "''") + "'";
            case null, default -> throw invalid("A value is a text, a number or a date");
        };
    }

    private static String column(List<String> columns, String name) {
        return required(Choice.of(columns, "column", name), "column");
    }

    private static <T> T required(T value, String name) {
        if (value == null) {
            throw invalid(name + " is missing");
        }
        return value;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static ReportException invalid(String message) {
        return new ReportException(ReportError.INVALID_INPUT, message);
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }

    @Override
    public boolean areFor(AccessScope scope, boolean sqlOn) {
        return !sqlOn;
    }
}
