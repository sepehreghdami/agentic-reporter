package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Dimension;
import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRunner;
import com.agenticreporter.reports.QueryResult;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.agenticreporter.pack.restaurant.report.Fields.BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.MAX_DAYS;
import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.Dimension.DAY;
import static com.agenticreporter.reports.Dimension.MONTH;
import static com.agenticreporter.reports.Measure.total;

/** Money that came in, with tax and tips. So it is more than the sales. Refunds are not subtracted. */
@Service
public class GetPaymentsUseCase {

    private static final GroupedReport REPORT = GroupedReport.of("payments", MAX_DAYS,
            List.of(total("amount", "sum(amount)", AMOUNT),
                    total("payments", "count(*)", NUMBER)),
            "payments",
            List.of(Dimension.text("method"), BY_BRANCH, DAY, MONTH),
            List.of(BRANCH));

    private final GroupedReportRunner runner;

    GetPaymentsUseCase(GroupedReportRunner runner) {
        this.runner = runner;
    }

    public QueryResult execute(FiguresQuery query, AccessScope scope) {
        return runner.run(REPORT, query.toRequest(REPORT, null), scope);
    }
}
