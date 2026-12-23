package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRunner;
import com.agenticreporter.reports.QueryResult;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.agenticreporter.pack.restaurant.report.Fields.BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_BRANCH;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_CATEGORY;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_CHANNEL;
import static com.agenticreporter.pack.restaurant.report.Fields.BY_PRODUCT;
import static com.agenticreporter.pack.restaurant.report.Fields.CATEGORY;
import static com.agenticreporter.pack.restaurant.report.Fields.CHANNEL;
import static com.agenticreporter.pack.restaurant.report.Fields.MAX_DAYS;
import static com.agenticreporter.pack.restaurant.report.Fields.PRODUCT;
import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.Dimension.DAY;
import static com.agenticreporter.reports.Dimension.HOUR;
import static com.agenticreporter.reports.Dimension.MONTH;
import static com.agenticreporter.reports.Dimension.WEEK;
import static com.agenticreporter.reports.Dimension.WEEKDAY;
import static com.agenticreporter.reports.Measure.total;

/** What was sold: net amount, pieces and orders per product or per another group. */
@Service
public class GetProductSalesUseCase {

    private static final GroupedReport REPORT = GroupedReport.of("order_items", MAX_DAYS,
            List.of(total("sales", "sum(net)", AMOUNT),
                    total("quantity", "sum(quantity)", NUMBER),
                    total("orders", "count(DISTINCT order_id)", NUMBER)),
            "orders",
            List.of(BY_PRODUCT, BY_CATEGORY, DAY, WEEK, MONTH, WEEKDAY, HOUR, BY_BRANCH, BY_CHANNEL),
            List.of(PRODUCT, CATEGORY, BRANCH, CHANNEL));

    private final GroupedReportRunner runner;

    GetProductSalesUseCase(GroupedReportRunner runner) {
        this.runner = runner;
    }

    public QueryResult execute(FiguresQuery query, AccessScope scope) {
        return runner.run(REPORT, query.toRequest(REPORT, "product"), scope);
    }
}
