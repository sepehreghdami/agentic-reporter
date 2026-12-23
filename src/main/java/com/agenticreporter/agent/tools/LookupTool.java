package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.agent.Run;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.reports.NameDirectory;
import com.agenticreporter.reports.NameMatcher;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Finds what the owner may mean: a name, a term or a day. */
@Component
class LookupTool implements AgentTools {

    private static final int MAX_NAMES = 60;

    record Input(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks for") String purpose,
                 @ToolParam(description = "One name, one term or one day, such as 15 Azar or 1405-09-15") String text) implements ToolInput {
    }

    private final NameDirectory names;
    private final BusinessPack pack;
    private final List<ToolCallback> tools;

    LookupTool(ToolFactory factory, NameDirectory names, BusinessPack pack) {
        this.names = names;
        this.pack = pack;
        this.tools = List.of(factory.tool("lookup", """
                Exact names of %s; the meaning of a term; the date of a day in the business calendar.""".formatted(String.join(", ", pack.nameKinds())), Input.class, this::find));
    }

    private ToolOutput find(Input input, Run run) {
        if (input.text() == null || input.text().isBlank()) {
            throw new ReportException(ReportError.INVALID_INPUT, "text is missing");
        }
        String text = input.text().strip();
        Map<String, Object> found = new LinkedHashMap<>();
        List<NameDirectory.Entry> all = names.all(run.scope());
        List<Map<String, String>> exact = describe(all.stream().filter(entry -> entry.isCalled(text)));
        if (!exact.isEmpty()) {
            found.put("names", exact);
        } else {
            List<String> close = NameMatcher.close(text, all.stream().flatMap(entry -> Stream.of(entry.name(), entry.alias())).filter(java.util.Objects::nonNull).toList());
            if (!close.isEmpty()) {
                found.put("close_names", describe(all.stream().filter(entry -> close.contains(entry.name()) || close.contains(entry.alias()))));
            }
        }
        List<String> terms = pack.terms().entrySet().stream().filter(term -> matches(term.getKey(), text)).map(term -> term.getKey() + ": " + term.getValue()).toList();
        if (!terms.isEmpty()) {
            found.put("terms", terms);
        }
        DayFinder.find(text, run.scope().business(), run.today()).ifPresent(day -> found.put("day", day));
        if (found.isEmpty()) {
            found.put("message", "Nothing is called like this. Names that exist are listed here.");
            found.put("names", describe(all.stream()));
        }
        return new ToolOutput.Reply(found);
    }

    private static boolean matches(String term, String text) {
        String one = NameMatcher.normalize(term);
        String other = NameMatcher.normalize(text);
        return one.contains(other) || other.contains(one);
    }

    private static List<Map<String, String>> describe(Stream<NameDirectory.Entry> entries) {
        return new ArrayList<>(entries.map(entry -> Map.of("kind", entry.kind(), "name", entry.name())).distinct().limit(MAX_NAMES).toList());
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
