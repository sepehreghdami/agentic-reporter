package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRunner;
import com.agenticreporter.reports.QueryResult;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.agenticreporter.pack.restaurant.report.Fields.BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_CHANNEL;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_EMPLOYEE;
import static com.agenticreporter.pack.restaurant.report.Fields.CHANNEL;
import static com.agenticreporter.pack.restaurant.report.Fields.EMPLOYEE;
import static com.agenticreporter.pack.restaurant.report.Fields.MAX_DAYS;
import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.ColumnKind.PERCENT;
import static com.agenticreporter.reports.Dimension.DAY;
import static com.agenticreporter.reports.Dimension.HOUR;
import static com.agenticreporter.reports.Dimension.MONTH;
import static com.agenticreporter.reports.Dimension.WEEK;
import static com.agenticreporter.reports.Dimension.WEEKDAY;
import static com.agenticreporter.reports.Measure.ratio;
import static com.agenticreporter.reports.Measure.total;

/** The cancellation rate is the share of cancelled orders among all closed and cancelled orders. */
@Service
public class GetCancellationsUseCase {

    private static final String CANCELLED = "count(*) FILTER (WHERE status = 'CANCELLED')";

    private static final GroupedReport REPORT = GroupedReport.of("orders", MAX_DAYS,
            List.of(total("cancelled_orders", CANCELLED, NUMBER),
                    total("all_orders", "count(*)", NUMBER),
                    ratio("cancellation_rate_pct", "round(" + CANCELLED + " * 100.0 / nullif(count(*), 0), 1)", PERCENT),
                    total("cancelled_amount", "sum(cancelled_amount)", AMOUNT)),
            "all_orders",
            List.of(DAY, WEEK, MONTH, WEEKDAY, HOUR, BY_BRANCH, BY_CHANNEL, BY_EMPLOYEE),
            List.of(BRANCH, CHANNEL, EMPLOYEE));

    private final GroupedReportRunner runner;

    GetCancellationsUseCase(GroupedReportRunner runner) {
        this.runner = runner;
    }

    public QueryResult execute(FiguresQuery query, AccessScope scope) {
        return runner.run(REPORT, query.toRequest(REPORT, null), scope);
    }
}
