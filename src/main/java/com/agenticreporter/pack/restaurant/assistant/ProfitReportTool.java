package com.agenticreporter.pack.restaurant.assistant;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.agent.UsedPeriod;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.pack.restaurant.report.FiguresQuery;
import com.agenticreporter.pack.restaurant.report.GetProfitUseCase;
import com.agenticreporter.reports.DataState;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/** The report about margins. For a user who may not see costs this tool does not exist. */
@Component
class ProfitReportTool implements AgentTools {

    record Profit(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
        @ToolParam(description = "First day, such as 2026-12-01") String from,
        @ToolParam(description = "Last day, included") String to,
        @ToolParam(required = false, description = "First day of a second period to compare with. Adds previous_ and change columns") String compareFrom,
        @ToolParam(required = false, description = "Last day of the second period, included") String compareTo,
        @ToolParam(required = false, description = "One of product, category, branch, day, week, month. Default: product") String groupBy,
        @ToolParam(required = false) String product,
        @ToolParam(required = false) String category,
        @ToolParam(required = false) String branch,
        @ToolParam(required = false, description = "DINE_IN, TAKEAWAY or DELIVERY") String channel,
        @ToolParam(required = false, description = "Any column of the result") String orderBy,
        @ToolParam(required = false, description = "asc or desc") String direction,
        @ToolParam(required = false) Integer limit) implements PeriodInput {

        FiguresQuery toQuery() {
            return new FiguresQuery(PeriodInput.day("from", from), PeriodInput.day("to", to), PeriodInput.day("compare_from", compareFrom), PeriodInput.day("compare_to", compareTo), groupBy,
                    branch, channel, null, product, category, orderBy, direction, limit);
        }
    }

    private final List<ToolCallback> tools;

    ProfitReportTool(ToolFactory factory, DataState dataState, GetProfitUseCase getProfit) {
        this.tools = List.of(factory.dataTool("get_profit", "Certified. Gross margin, sales, cost, margin in percent and quantity.", Profit.class, (input, run) -> {
            List<UsedPeriod> periods = input.usedPeriods(dataState, run.scope());
            return new ToolOutput.Figures(getProfit.execute(input.toQuery(), run.scope()), null, periods);
        }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }

    @Override
    public boolean areFor(AccessScope scope, boolean sqlOn) {
        return scope.seesCosts();
    }
}
