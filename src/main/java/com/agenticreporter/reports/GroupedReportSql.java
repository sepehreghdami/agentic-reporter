package com.agenticreporter.reports;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.BusinessProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Builds the query of a grouped report. All pieces of SQL come from the definition of the report. The words of the caller
 * only choose between them, and every value is a parameter.
 */
final class GroupedReportSql {

    /** The query together with the columns of its result. */
    record Built(SqlQuery query, List<Column> columns) {
    }

    private final GroupedReport report;
    private final Dimension dimension;
    private final Periods periods;
    private final Map<String, String> filters;
    private final BusinessProfile business;
    private final List<Object> parameters = new ArrayList<>();
    private final List<Column> columns = new ArrayList<>();
    private final List<String> selected = new ArrayList<>();

    private GroupedReportSql(GroupedReport report, Dimension dimension, Periods periods, Map<String, String> filters, BusinessProfile business) {
        this.report = report;
        this.dimension = dimension;
        this.periods = periods;
        this.filters = filters;
        this.business = business;
    }

    /** @param rows the largest number of rows, or null */
    static Built build(GroupedReport report, Dimension dimension, Periods periods, Map<String, String> filters, BusinessProfile business,
                       String orderBy, String direction, Integer rows) {
        return new GroupedReportSql(report, dimension, periods, filters, business).build(orderBy, direction, rows);
    }

    private Built build(String orderBy, String direction, Integer rows) {
        StringBuilder sql = new StringBuilder("WITH a AS (").append(totals(periods.main())).append(")");
        if (periods.compared()) {
            sql.append(", b AS (").append(totals(periods.comparison())).append(")");
        }
        selectGroup();
        report.measures().forEach(this::selectMeasure);
        sql.append(" SELECT ").append(String.join(", ", selected)).append(" FROM a").append(comparisonJoin());
        sql.append(" ORDER BY ").append(order(orderBy, direction));
        if (rows != null) {
            sql.append(" LIMIT ").append(rows.intValue());
        }
        return new Built(new SqlQuery(sql.toString(), parameters), List.copyOf(columns));
    }

    /** All figures of one period, one row per group. */
    private String totals(Period period) {
        List<String> parts = new ArrayList<>();
        if (dimension != null) {
            parts.add(dimension.sql() + " AS grp");
            if (dimension.position() != null) {
                parts.add(dimension.position() + " AS pos");
                parameters.addAll(dimension.origin().apply(business, period.from()));
            }
        }
        report.measures().forEach(measure -> parts.add(value(measure) + " AS " + measure.name()));

        StringBuilder sql = new StringBuilder("SELECT ").append(String.join(", ", parts))
                .append(" FROM ").append(report.view()).append(" WHERE business_date BETWEEN ? AND ?");
        parameters.add(period.from());
        parameters.add(period.to());
        filters.forEach((column, value) -> {
            sql.append(" AND ").append(column).append(" = ?");
            parameters.add(value);
        });
        if (dimension != null) {
            sql.append(dimension.position() == null ? " GROUP BY 1" : " GROUP BY 1, 2");
        }
        return sql.toString();
    }

    private static String value(Measure measure) {
        return measure.zeroIfNone() ? "coalesce(" + measure.sql() + ", 0)" : measure.sql();
    }

    private void selectGroup() {
        if (dimension == null) {
            return;
        }
        boolean twoPeriods = periods.compared();
        select(twoPeriods && !dimension.inTime() ? "coalesce(a.grp, b.grp)" : "a.grp", dimension.name(), dimension.kind());
        if (twoPeriods && dimension.inTime()) {
            select("b.grp", "previous_" + dimension.name(), dimension.kind());
        }
    }

    private void selectMeasure(Measure measure) {
        String now = side("a", measure);
        select(now, measure.name(), measure.kind());
        if (!periods.compared()) {
            return;
        }
        String before = side("b", measure);
        select(before, "previous_" + measure.name(), measure.kind());
        if (measure.kind() == ColumnKind.PERCENT) {
            select("%s - %s".formatted(now, before), measure.name() + "_change_points", ColumnKind.NUMBER);
        } else {
            select("%s - %s".formatted(now, before), measure.name() + "_change", measure.kind());
            select("round((%1$s - %2$s) * 100.0 / nullif(%2$s, 0), 1)".formatted(now, before), measure.name() + "_change_pct", ColumnKind.PERCENT);
        }
    }

    /** A group that exists in only one of the two periods has zero sales in the other. */
    private String side(String period, Measure measure) {
        String column = period + "." + measure.name();
        return measure.zeroIfNone() && periods.compared() ? "coalesce(" + column + ", 0)" : column;
    }

    private void select(String sql, String name, ColumnKind kind) {
        selected.add(sql + " AS " + name);
        columns.add(new Column(name, kind));
    }

    private String comparisonJoin() {
        if (!periods.compared()) {
            return "";
        }
        if (dimension == null) {
            return " CROSS JOIN b";
        }
        return dimension.inTime() ? " FULL JOIN b ON b.pos = a.pos" : " FULL JOIN b ON b.grp = a.grp";
    }

    /** The column numbers of the result are used, because a name could also mean a column of the two periods. */
    private String order(String orderBy, String direction) {
        String natural = natural();
        if (orderBy == null) {
            boolean byTime = dimension == null || dimension.position() != null;
            return byTime ? natural : 2 + " DESC NULLS LAST, " + natural;
        }
        int column = names().indexOf(Choice.of(names(), "order_by", orderBy)) + 1;
        SortDirection chosen = Choice.of(SortDirection.class, "direction", direction);
        boolean text = columns.get(column - 1).kind() == ColumnKind.TEXT || columns.get(column - 1).kind() == ColumnKind.DATE;
        SortDirection used = chosen != null ? chosen : text ? SortDirection.ASC : SortDirection.DESC;
        boolean byGroup = dimension != null && column == 1;
        return (byGroup && dimension.position() != null ? natural : String.valueOf(column)) + " " + used + " NULLS LAST, " + natural;
    }

    private String natural() {
        if (dimension == null) {
            return "1";
        }
        String column = dimension.position() == null ? "grp" : "pos";
        return periods.compared() ? "coalesce(a.%1$s, b.%1$s)".formatted(column) : "a." + column;
    }

    private List<String> names() {
        return columns.stream().map(Column::name).collect(Collectors.toList());
    }
}
