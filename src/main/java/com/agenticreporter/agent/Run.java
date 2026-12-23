package com.agenticreporter.agent;

import com.agenticreporter.answer.Block;
import com.agenticreporter.answer.Evidence;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Label;
import com.agenticreporter.results.StoredResult;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ToolContext;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * One question while the assistant works on it. The tools get this object through the {@link ToolContext}, so the model
 * neither sees nor chooses the user. One thread works on a run, step by step.
 */
public final class Run {

    private static final String KEY = "run";

    private final UUID id;
    private final AccessScope scope;
    private final String question;
    private final LocalDate today;
    private final boolean sqlOn;
    private final Budget budget;
    private final BooleanSupplier wanted;
    private final Evidence evidence;
    private final Map<String, StoredResult> results = new LinkedHashMap<>();
    private final Map<String, Block.Chart> charts = new LinkedHashMap<>();
    private final List<UsedPeriod> periods = new ArrayList<>();
    private List<Message> messages = List.of();
    private OwnerQuestion ownerQuestion;
    private boolean planned;
    private boolean disturbed;
    private int steps;
    private int queries;
    private int resultCount;

    /** @param wanted whether the run is still in the state RUNNING. It is asked before every call of the model */
    public Run(UUID id, AccessScope scope, String question, LocalDate today, boolean sqlOn, Budget budget, BooleanSupplier wanted) {
        this.id = id;
        this.scope = scope;
        this.question = question;
        this.today = today;
        this.sqlOn = sqlOn;
        this.budget = budget;
        this.wanted = wanted;
        this.evidence = new Evidence(scope.business().amountUnit());
    }

    Map<String, Object> asToolContext() {
        return Map.of(KEY, this);
    }

    static Run from(ToolContext context) {
        if (context.getContext().get(KEY) instanceof Run run) {
            return run;
        }
        throw new IllegalStateException("A tool was called without a run");
    }

    /** @throws RunStopped if the owner has stopped the run or its budget is used */
    void checkBeforeModelCall() {
        if (!wanted.getAsBoolean()) {
            throw new RunStopped(RunStopped.Reason.CANCELLED);
        }
        if (budget.isUsed()) {
            throw new RunStopped(RunStopped.Reason.LIMIT_REACHED);
        }
    }

    int nextStep() {
        return ++steps;
    }

    String nextResultId() {
        return "r" + ++resultCount;
    }

    public String nextChartId() {
        return "c" + (charts.size() + 1);
    }

    void add(StoredResult result) {
        results.put(result.id(), result);
    }

    public void add(Block.Chart chart) {
        charts.put(chart.chartId(), chart);
    }

    void addPeriods(List<UsedPeriod> used) {
        periods.addAll(used);
    }

    /** @return true if this is at least the third query and the model has not written a plan */
    boolean countQueryAndNeedsPlan() {
        return ++queries >= 3 && !planned;
    }

    public void markPlanned() {
        planned = true;
    }

    /** A step failed for a reason that may be gone tomorrow, such as a timeout. */
    void markDisturbed() {
        disturbed = true;
    }

    boolean isDisturbed() {
        return disturbed;
    }

    public void askOwner(OwnerQuestion question) {
        this.ownerQuestion = question;
    }

    void rememberMessages(List<Message> messages) {
        this.messages = messages;
    }

    public UUID id() {
        return id;
    }

    public AccessScope scope() {
        return scope;
    }

    public String question() {
        return question;
    }

    public LocalDate today() {
        return today;
    }

    public boolean sqlOn() {
        return sqlOn;
    }

    public Budget budget() {
        return budget;
    }

    public Evidence evidence() {
        return evidence;
    }

    public Map<String, StoredResult> results() {
        return Collections.unmodifiableMap(results);
    }

    public Map<String, Block.Chart> charts() {
        return Collections.unmodifiableMap(charts);
    }

    public List<UsedPeriod> periods() {
        return List.copyOf(periods);
    }

    public OwnerQuestion ownerQuestion() {
        return ownerQuestion;
    }

    /** Everything that the model got with its last call, with all steps and results so far. */
    List<Message> messages() {
        return messages;
    }

    /** One computed figure makes the whole answer a computed one. Null if there are no figures. */
    public Label label() {
        if (results.isEmpty()) {
            return null;
        }
        return results.values().stream().allMatch(result -> result.label() == Label.CERTIFIED) ? Label.CERTIFIED : Label.COMPUTED;
    }
}
