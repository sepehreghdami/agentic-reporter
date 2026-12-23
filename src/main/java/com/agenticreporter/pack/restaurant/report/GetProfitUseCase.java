package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRunner;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.agenticreporter.pack.restaurant.report.Fields.BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_CATEGORY;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_PRODUCT;
import static com.agenticreporter.pack.restaurant.report.Fields.CATEGORY;
import static com.agenticreporter.pack.restaurant.report.Fields.CHANNEL;
import static com.agenticreporter.pack.restaurant.report.Fields.MAX_DAYS;
import static com.agenticreporter.pack.restaurant.report.Fields.PRODUCT;
import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.ColumnKind.PERCENT;
import static com.agenticreporter.reports.Dimension.DAY;
import static com.agenticreporter.reports.Dimension.MONTH;
import static com.agenticreporter.reports.Dimension.WEEK;
import static com.agenticreporter.reports.Measure.ratio;
import static com.agenticreporter.reports.Measure.total;

/** Gross margin: sales minus the cost of the items sold. It is not net profit, because wages and rent are not included. */
@Service
public class GetProfitUseCase {

    private static final GroupedReport REPORT = GroupedReport.of("order_items", MAX_DAYS,
            List.of(total("gross_margin", "sum(net - cost)", AMOUNT),
                    total("sales", "sum(net)", AMOUNT),
                    total("cost", "sum(cost)", AMOUNT),
                    ratio("margin_pct", "round(sum(net - cost) * 100 / nullif(sum(net), 0), 1)", PERCENT),
                    total("quantity", "sum(quantity)", NUMBER)),
            "quantity",
            List.of(BY_PRODUCT, BY_CATEGORY, BY_BRANCH, DAY, WEEK, MONTH),
            List.of(PRODUCT, CATEGORY, BRANCH, CHANNEL));

    private final GroupedReportRunner runner;

    GetProfitUseCase(GroupedReportRunner runner) {
        this.runner = runner;
    }

    public QueryResult execute(FiguresQuery query, AccessScope scope) {
        if (!scope.seesCosts()) {
            throw new ReportException(ReportError.NOT_ALLOWED, "This user may not see costs and margins");
        }
        return runner.run(REPORT, query.toRequest(REPORT, "product"), scope);
    }
}
