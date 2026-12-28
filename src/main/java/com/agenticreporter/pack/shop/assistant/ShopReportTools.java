package com.agenticreporter.pack.shop.assistant;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.Run;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.agent.UsedPeriod;
import com.agenticreporter.pack.shop.report.FiguresQuery;
import com.agenticreporter.pack.shop.report.GetCancellationsUseCase;
import com.agenticreporter.pack.shop.report.GetTransactionsUseCase;
import com.agenticreporter.pack.shop.report.GetProductSalesUseCase;
import com.agenticreporter.pack.shop.report.GetSalesUseCase;
import com.agenticreporter.pack.shop.report.ListOrdersUseCase;
import com.agenticreporter.pack.shop.report.OrdersQuery;
import com.agenticreporter.reports.DataState;
import com.agenticreporter.reports.QueryResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

/** The ready-made reports as tools. They call the same use cases as the REST endpoints, with the same checks and limits. */
@Component
class ShopReportTools implements AgentTools {

    record Sales(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "First day of a second period to compare with. Adds previous_ and change columns") String compareFrom,
        @ToolParam(required = false, description = "Last day of the second period, included") String compareTo,
        @ToolParam(required = false, description = "One of day, week, month, weekday, hour, branch, channel, employee") String groupBy,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "WEB, APP or IN_STORE") String channel,
        @ToolParam(required = false) String employee,
        @ToolParam(required = false, description = "Any column of the result") String orderBy,
        @ToolParam(required = false, description = "asc or desc") String direction,
        @ToolParam(required = false) Integer limit) implements PeriodInput {

        FiguresQuery toQuery() {
            return new FiguresQuery(PeriodInput.day("from", from), PeriodInput.day("to", to), PeriodInput.day("compare_from", compareFrom), PeriodInput.day("compare_to", compareTo), groupBy,
                    branch, channel, employee, null, null, orderBy, direction, limit);
        }
    }

    record ProductSales(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "First day of a second period to compare with. Adds previous_ and change columns") String compareFrom,
        @ToolParam(required = false, description = "Last day of the second period, included") String compareTo,
        @ToolParam(required = false, description = "One of product, category, day, week, month, weekday, hour, branch, channel. Default: product") String groupBy,
        @ToolParam(required = false) String product,
        @ToolParam(required = false) String category,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "WEB, APP or IN_STORE") String channel,
        @ToolParam(required = false, description = "Any column of the result") String orderBy,
        @ToolParam(required = false, description = "asc or desc") String direction,
        @ToolParam(required = false) Integer limit) implements PeriodInput {

        FiguresQuery toQuery() {
            return new FiguresQuery(PeriodInput.day("from", from), PeriodInput.day("to", to), PeriodInput.day("compare_from", compareFrom), PeriodInput.day("compare_to", compareTo), groupBy,
                    branch, channel, null, product, category, orderBy, direction, limit);
        }
    }

    record Cancellations(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "First day of a second period to compare with. Adds previous_ and change columns") String compareFrom,
        @ToolParam(required = false, description = "Last day of the second period, included") String compareTo,
        @ToolParam(required = false, description = "One of day, week, month, weekday, hour, branch, channel, employee") String groupBy,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "WEB, APP or IN_STORE") String channel,
        @ToolParam(required = false) String employee,
        @ToolParam(required = false, description = "Any column of the result") String orderBy,
        @ToolParam(required = false, description = "asc or desc") String direction,
        @ToolParam(required = false) Integer limit) implements PeriodInput {

        FiguresQuery toQuery() {
            return new FiguresQuery(PeriodInput.day("from", from), PeriodInput.day("to", to), PeriodInput.day("compare_from", compareFrom), PeriodInput.day("compare_to", compareTo), groupBy,
                    branch, channel, employee, null, null, orderBy, direction, limit);
        }
    }

    record Transactions(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "First day of a second period to compare with. Adds previous_ and change columns") String compareFrom,
        @ToolParam(required = false, description = "Last day of the second period, included") String compareTo,
        @ToolParam(required = false, description = "One of method, branch, day, month") String groupBy,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "Any column of the result") String orderBy,
        @ToolParam(required = false, description = "asc or desc") String direction,
        @ToolParam(required = false) Integer limit) implements PeriodInput {

        FiguresQuery toQuery() {
            return new FiguresQuery(PeriodInput.day("from", from), PeriodInput.day("to", to), PeriodInput.day("compare_from", compareFrom), PeriodInput.day("compare_to", compareTo), groupBy,
                    branch, null, null, null, null, orderBy, direction, limit);
        }
    }

    record Orders(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "COMPLETED, the default, or CANCELLED") String status,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "WEB, APP or IN_STORE") String channel,
        @ToolParam(required = false) String employee) implements PeriodInput {
    }

    private final DataState dataState;
    private final List<ToolCallback> tools;

    ShopReportTools(ToolFactory factory, DataState dataState, GetSalesUseCase getSales, GetProductSalesUseCase getProductSales, GetCancellationsUseCase getCancellations,
                          GetTransactionsUseCase getTransactions, ListOrdersUseCase listOrders) {
        this.dataState = dataState;
        this.tools = List.of(
                factory.dataTool("get_sales", "Certified. Sales, completed orders, average order value and discount of a period.", Sales.class,
                        (input, run) -> report(input, run, () -> getSales.execute(input.toQuery(), run.scope()))),
                factory.dataTool("get_product_sales", "Certified. Sales, quantity and number of orders per product or per another group.", ProductSales.class,
                        (input, run) -> report(input, run, () -> getProductSales.execute(input.toQuery(), run.scope()))),
                factory.dataTool("get_cancellations", "Certified. Cancelled orders, all orders, cancellation rate and cancelled amount.", Cancellations.class,
                        (input, run) -> report(input, run, () -> getCancellations.execute(input.toQuery(), run.scope()))),
                factory.dataTool("get_transactions", "Certified. Payments received, refunds and the difference, with tax and shipping.", Transactions.class,
                        (input, run) -> report(input, run, () -> getTransactions.execute(input.toQuery(), run.scope()))),
                factory.dataTool("list_orders", "Certified. One line per order, at most 92 days per call.", Orders.class,
                        (input, run) -> report(input, run, () -> listOrders.execute(new OrdersQuery(PeriodInput.day("from", input.from()), PeriodInput.day("to", input.to()),
                                input.status(), input.branch(), input.channel(), input.employee()), run.scope()))));
    }

    private ToolOutput report(PeriodInput input, Run run, Supplier<QueryResult> useCase) {
        List<UsedPeriod> periods = input.usedPeriods(dataState, run.scope());
        return new ToolOutput.Figures(useCase.get(), null, periods);
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
