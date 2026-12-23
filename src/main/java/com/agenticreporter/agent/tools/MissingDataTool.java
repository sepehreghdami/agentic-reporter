package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.agent.Run;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.gaps.GapKind;
import com.agenticreporter.gaps.GapTickets;
import com.agenticreporter.reports.Choice;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Opens or counts a ticket for something that the system does not have. */
@Component
class MissingDataTool implements AgentTools {

    private static final String MISSING_REPORT = "missing_report";

    record Input(@ToolParam(description = "One of the topics in the description of this tool") String topic,
                 @ToolParam(description = "What the owner wanted to know, in one sentence") String detail) implements ToolInput {
    }

    private final GapTickets tickets;
    private final BusinessPack pack;
    private final List<ToolCallback> tools;

    MissingDataTool(ToolFactory factory, GapTickets tickets, BusinessPack pack) {
        this.tickets = tickets;
        this.pack = pack;
        this.tools = List.of(factory.tool("report_missing_data", """
                Opens or counts a ticket for data that the system does not have. Returns the ticket number. Topics: %s; and %s, \
                if the data exists but no tool can answer the question.""".formatted(String.join(", ", pack.missingDataTopics().keySet()), MISSING_REPORT), Input.class, this::record));
    }

    private ToolOutput record(Input input, Run run) {
        List<String> topics = new ArrayList<>(pack.missingDataTopics().keySet());
        topics.add(MISSING_REPORT);
        String topic = Choice.of(topics, "topic", input.topic());
        if (topic == null) {
            throw new ReportException(ReportError.INVALID_INPUT, "topic is one of " + String.join(", ", topics));
        }
        long ticket = topic.equals(MISSING_REPORT)
                ? tickets.record(GapKind.MISSING_REPORT, MISSING_REPORT, "Questions that no report could answer", pack.reportTeam(), run.id())
                : tickets.record(GapKind.MISSING_DATA, topic, "Missing data: " + topic, pack.missingDataTopics().get(topic), run.id());
        run.evidence().addKnown(ticket);
        return new ToolOutput.Reply(Map.of("ticket", ticket));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
