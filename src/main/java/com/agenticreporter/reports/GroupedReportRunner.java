package com.agenticreporter.reports;

import com.agenticreporter.identity.AccessScope;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Checks a request, runs it behind the access lock, and adds the notes that a reader of the figures needs. */
@Component
public class GroupedReportRunner {

    private static final int MAX_ROWS = 1_000;

    private final QueryRunner queryRunner;
    private final NameDirectory names;
    private final PeriodNotes periodNotes;

    GroupedReportRunner(QueryRunner queryRunner, NameDirectory names, PeriodNotes periodNotes) {
        this.queryRunner = queryRunner;
        this.names = names;
        this.periodNotes = periodNotes;
    }

    public QueryResult run(GroupedReport report, GroupedReportRequest request, AccessScope scope) {
        String groupBy = Choice.of(report.dimensions().keySet(), "group_by", request.groupBy());
        Dimension dimension = groupBy == null ? null : report.dimensions().get(groupBy);
        Map<String, String> filters = checked(report, request.filters(), scope);
        int limit = limit(request.limit());

        GroupedReportSql.Built built = GroupedReportSql.build(report, dimension, request.periods(), filters, scope.business(),
                request.orderBy(), request.direction(), limit + 1);                         // one more shows that there are more
        QueryResult found = queryRunner.run(scope, built.query(), built.columns());

        List<String> notes = new ArrayList<>(periodNotes.of(request.periods(), scope));
        if (nothingFound(report, found)) {
            notes.add("No row matches. That is not the same as zero sales: check the period and the filters");
        }
        boolean complete = found.rows().size() <= limit;
        if (!complete) {
            notes.add("Only the first %d groups are listed; there are more".formatted(limit));
        }
        return new QueryResult(found.label(), found.columns(), complete ? found.rows() : found.rows().subList(0, limit), complete, List.copyOf(notes));
    }

    private Map<String, String> checked(GroupedReport report, Map<String, String> filters, AccessScope scope) {
        Map<String, String> checked = new LinkedHashMap<>();
        filters.forEach((column, value) -> {
            if (value == null || value.isBlank()) {
                return;
            }
            Filter filter = report.filters().get(column);
            if (filter == null) {
                throw new ReportException(ReportError.INVALID_INPUT, "This report has no filter " + column + ". It has: " + String.join(", ", report.filters().keySet()));
            }
            checked.put(column, filter.isName() ? names.require(scope, column, value) : Choice.of(filter.allowed(), column, value));
        });
        return checked;
    }

    private static int limit(Integer limit) {
        if (limit == null) {
            return MAX_ROWS;
        }
        if (limit < 1 || limit > MAX_ROWS) {
            throw new ReportException(ReportError.INVALID_INPUT, "limit is a number from 1 to " + MAX_ROWS);
        }
        return limit;
    }

    private static boolean nothingFound(GroupedReport report, QueryResult result) {
        int count = result.indexOf(report.count());
        return result.rows().stream().allMatch(row -> new BigDecimal(row.get(count).toString()).signum() == 0);
    }
}
