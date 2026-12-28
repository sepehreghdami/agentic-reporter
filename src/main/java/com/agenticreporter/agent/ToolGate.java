package com.agenticreporter.agent;

import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Label;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.results.Cells;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.ResultStore;
import com.agenticreporter.results.StoredResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Every call of a tool goes through here, so the budget, the log, the progress of the owner and the storing of results
 * exist only once. The gate never throws because of a tool: the model gets a result or an error that it can understand.
 * That error is what makes the loop correct itself: "There is no parameter product. The parameters are: ..." comes back as
 * the result of the call, and the model tries again with its next step.
 */
@Component
class ToolGate {

    private static final Logger log = LoggerFactory.getLogger(ToolGate.class);

    private final RunSteps steps;
    private final ResultStore resultStore;
    private final BusinessPack pack;
    private final JsonMapper json;
    private final JsonMapper strictJson;

    ToolGate(RunSteps steps, ResultStore resultStore, BusinessPack pack, JsonMapper json) {
        this.steps = steps;
        this.resultStore = resultStore;
        this.pack = pack;
        this.json = json;
        this.strictJson = json.rebuild()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)              // a misspelt filter must not be ignored
                .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                .build();
    }

    <I extends ToolInput> String call(Run run, String tool, boolean readsData, String arguments, Class<I> type, ToolWork<I> work) {
        run.budget().countToolCall();
        if (readsData && run.budget().isNearlyUsed()) {                                  // charts and calculations still work
            run.markDisturbed();
            return error("BUDGET_USED", "Write the answer now with the results you have. Say what is open.");
        }
        int step = run.nextStep();
        long begin = System.nanoTime();
        String written = arguments == null || arguments.isBlank() ? "{}" : arguments.replace("\\u0000", "");
        I input;
        try {
            input = strictJson.readValue(written, type);
        } catch (JacksonException e) {
            steps.begin(run.id(), step, tool, null, json.writeValueAsString(Map.of("unreadable", written)));
            return fail(run, step, begin, "INVALID_INPUT", explain(e));
        }
        log.debug("Step {}: {}", step, tool);
        steps.begin(run.id(), step, tool, input.purpose(), written);
        try {
            ToolOutput output = work.run(input, run);
            if (readsData) {
                run.budget().addQueryTime(Duration.ofNanos(System.nanoTime() - begin));
            }
            return succeed(run, step, begin, input.purpose(), output);
        } catch (ReportException e) {                                                   // expected: wrong input, not allowed, timeout
            if (e.error() == ReportError.TIMEOUT || e.error() == ReportError.TEMPORARILY_UNAVAILABLE) {
                run.markDisturbed();
            }
            return fail(run, step, begin, e.error().name(), e.getMessage());
        } catch (RuntimeException e) {                                                  // a bug: the details stay in our log
            run.markDisturbed();
            log.error("The tool {} failed in run {}", tool, run.id(), e);
            return fail(run, step, begin, "INTERNAL", "This step failed. Try another way or say that this part is not available.");
        }
    }

    /** For a name that is not in the list of tools. */
    String unknownTool(Run run, String tool) {
        run.budget().countToolCall();
        return error("UNKNOWN_TOOL", "There is no tool named %s. Use a tool from your list.".formatted(tool));
    }

    private String succeed(Run run, int step, long begin, String purpose, ToolOutput output) {
        log.debug("Step {}: done in {} ms", step, millisSince(begin));
        Object reply = switch (output) {
            case ToolOutput.Reply(Map<String, Object> content) -> {
                steps.succeed(run.id(), step, null, null, null, millisSince(begin));
                yield content;
            }
            case ToolOutput.Calculated(var value, var label) -> {
                StoredResult stored = new StoredResult(run.nextResultId(), purpose, label,
                        List.of(new ResultColumn("value", "value", ColumnKind.NUMBER)), List.of(List.of(Cells.plain(value))), true);
                run.evidence().addCalculated(value);
                keep(run, step, begin, stored, null);
                yield ModelView.of(stored, run.scope().business().calendar(), List.of());
            }
            case ToolOutput.Figures figures -> {
                StoredResult stored = stored(run, purpose, figures.result());
                ModelView view = ModelView.of(stored, run.scope().business().calendar(), notes(run, figures.result(), stored));
                run.evidence().addRows(stored, view.data() == null ? 0 : view.data().size());
                view.notes().forEach(run.evidence()::addText);
                figures.periods().forEach(used -> run.evidence().addKnown(used.period().days()));
                run.addPeriods(figures.periods());
                if (figures.result().label() == Label.CERTIFIED && figures.periods().isEmpty()) {
                    run.markDisturbed();                                            // nobody could tell when this figure changes, so the answer is not used again
                }
                keep(run, step, begin, stored, figures.executed());
                yield view;
            }
        };
        return json.writeValueAsString(reply);
    }

    private StoredResult stored(Run run, String purpose, QueryResult result) {
        List<ResultColumn> columns = result.columns().stream()
                .map(column -> new ResultColumn(column.name(), pack.columnTitle(column.name(), run.scope().business().locale()), column.kind())).toList();
        return new StoredResult(run.nextResultId(), purpose, result.label(), columns, Cells.plain(result.rows(), run.scope().business().timeZone()), result.complete());
    }

    private void keep(Run run, int step, long begin, StoredResult stored, String executed) {
        resultStore.save(run.id(), stored);
        run.add(stored);
        steps.succeed(run.id(), step, executed, stored.id(), stored.rows().size(), millisSince(begin));
    }

    private static List<String> notes(Run run, QueryResult result, StoredResult stored) {
        List<String> notes = new ArrayList<>(result.notes());
        if (stored.rows().isEmpty() && notes.stream().noneMatch(note -> note.startsWith("No row matches"))) {
            notes.add("No row matches. That is not the same as zero sales");
        }
        if (!result.complete() && notes.stream().noneMatch(note -> note.startsWith("Only the first"))) {
            notes.add("The result was cut at %d rows. There are more. Say so in the answer".formatted(stored.rows().size()));
        }
        if (run.countQueryAndNeedsPlan()) {
            notes.add("This question takes several steps. Call update_plan now");
        }
        return notes;
    }

    private String fail(Run run, int step, long begin, String code, String message) {
        log.info("Step {}: the model gets the error {}: {}", step, code, message);
        steps.fail(run.id(), step, code, millisSince(begin));
        run.evidence().addText(message);
        return error(code, message);
    }

    private String error(String code, String message) {
        return json.writeValueAsString(Map.of("error", code, "message", message));
    }

    private static String explain(JacksonException e) {
        return switch (e) {
            case UnrecognizedPropertyException unknown -> "There is no parameter %s. The parameters are: %s".formatted(unknown.getPropertyName(),
                    unknown.getKnownPropertyIds().stream().map(String::valueOf).collect(Collectors.joining(", ")));
            case DatabindException wrong when !wrong.getPath().isEmpty() -> "The value of %s has the wrong type".formatted(wrong.getPath().getFirst().getPropertyName());
            default -> "The input is not valid JSON for this tool";
        };
    }

    private static long millisSince(long begin) {
        return Duration.ofNanos(System.nanoTime() - begin).toMillis();
    }
}
