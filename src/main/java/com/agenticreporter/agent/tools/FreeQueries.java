package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.agent.Run;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.gaps.GapKind;
import com.agenticreporter.gaps.GapTickets;
import com.agenticreporter.sql.ModelQueries;
import org.springframework.stereotype.Component;

import java.util.List;

/** Runs a query of the model and counts its pattern. A pattern that comes back often is worth a ready-made report. */
@Component
class FreeQueries {

    private final ModelQueries queries;
    private final GapTickets tickets;
    private final BusinessPack pack;

    FreeQueries(ModelQueries queries, GapTickets tickets, BusinessPack pack) {
        this.queries = queries;
        this.tickets = tickets;
        this.pack = pack;
    }

    ToolOutput run(String sql, Run run) {
        ModelQueries.Outcome outcome = queries.run(sql, run.scope());
        tickets.record(GapKind.MISSING_REPORT, outcome.pattern(), "Often asked without a ready-made report", pack.reportTeam(), run.id());
        return new ToolOutput.Figures(outcome.result(), outcome.executed(), List.of());
    }
}
