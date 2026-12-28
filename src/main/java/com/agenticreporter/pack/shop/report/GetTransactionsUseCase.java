package com.agenticreporter.pack.shop.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Dimension;
import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRunner;
import com.agenticreporter.reports.QueryResult;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.agenticreporter.pack.shop.report.Fields.BRANCH;
import static com.agenticreporter.pack.shop.report.Fields.BY_BRANCH;
import static com.agenticreporter.pack.shop.report.Fields.MAX_DAYS;
import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.Dimension.DAY;
import static com.agenticreporter.reports.Dimension.MONTH;
import static com.agenticreporter.reports.Measure.total;

/** Money that came in and went back, with tax and shipping. So the payments are more than the sales. */
@Service
public class GetTransactionsUseCase {

    private static final GroupedReport REPORT = GroupedReport.of("transactions", MAX_DAYS,
            List.of(total("received", "sum(amount) FILTER (WHERE type = 'PAYMENT')", AMOUNT),
                    total("refunded", "sum(amount) FILTER (WHERE type = 'REFUND')", AMOUNT),
                    total("net_received", "sum(CASE type WHEN 'PAYMENT' THEN amount ELSE -amount END)", AMOUNT),
                    total("transactions", "count(*)", NUMBER)),
            "transactions",
            List.of(Dimension.text("method"), BY_BRANCH, DAY, MONTH),
            List.of(BRANCH));

    private final GroupedReportRunner runner;

    GetTransactionsUseCase(GroupedReportRunner runner) {
        this.runner = runner;
    }

    public QueryResult execute(FiguresQuery query, AccessScope scope) {
        return runner.run(REPORT, query.toRequest(REPORT, null), scope);
    }
}
