package com.agenticreporter.questions;

import com.agenticreporter.agent.AgentProperties;
import com.agenticreporter.agent.Budget;
import com.agenticreporter.agent.BudgetProperties;
import com.agenticreporter.agent.ModelProperties;
import com.agenticreporter.agent.ModelUnavailable;
import com.agenticreporter.agent.ReportAgent;
import com.agenticreporter.agent.Run;
import com.agenticreporter.answer.Answer;
import com.agenticreporter.answer.Block;
import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.FailureReason;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.RunOutcome;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.reports.DataTime;
import com.agenticreporter.reports.Label;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Works on the questions in the background: one virtual thread per question. It always leaves a run in a final state. */
@Component
class RunWorker {

    private static final Logger log = LoggerFactory.getLogger(RunWorker.class);
    private static final Duration GRACE = Duration.ofMinutes(1);
    /** Every line that the log gets while a question is answered carries the id of the run. */
    private static final String RUN_IN_LOG = "run";

    private final ReportAgent agent;
    private final Conversations conversations;
    private final Runs runs;
    private final StoredAnswers storedAnswers;
    private final DataTime dataTime;
    private final BudgetProperties budgetLimits;
    private final AgentProperties agentProperties;
    private final ModelProperties modelProperties;
    private final JsonMapper json;

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("run-timer").daemon().factory());
    private final Map<UUID, WorkingThread> working = new ConcurrentHashMap<>();
    private volatile boolean stopping;

    RunWorker(ReportAgent agent, Conversations conversations, Runs runs, StoredAnswers storedAnswers, DataTime dataTime, BudgetProperties budgetLimits,
              AgentProperties agentProperties, ModelProperties modelProperties, JsonMapper json) {
        this.agent = agent;
        this.conversations = conversations;
        this.runs = runs;
        this.storedAnswers = storedAnswers;
        this.dataTime = dataTime;
        this.budgetLimits = budgetLimits;
        this.agentProperties = agentProperties;
        this.modelProperties = modelProperties;
        this.json = json;
    }

    /**
     * @param answerKey the key for using the answer again, or null
     * @param whenOver  is called in any case at the end
     */
    void begin(StartedRun started, Question question, boolean sqlOn, String answerKey, Runnable whenOver) {
        threads.execute(() -> {
            try (MDC.MDCCloseable ignored = MDC.putCloseable(RUN_IN_LOG, started.runId().toString())) {
                work(started, question, sqlOn, answerKey);
            } catch (RuntimeException e) {                                              // only if the final state could not be stored
                log.error("Run {} has no final state. The clean-up will end it", started.runId(), e);
            } finally {
                whenOver.run();
            }
        });
    }

    /** The owner has stopped the run. If another copy works on it, that copy notices before its next call of the model. */
    void interrupt(UUID runId) {
        WorkingThread thread = working.get(runId);
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void work(StartedRun started, Question question, boolean sqlOn, String answerKey) {
        LocalDate today = dataTime.today(question.scope().business());
        Run run = new Run(started.runId(), question.scope(), question.text(), today, sqlOn, new Budget(budgetLimits), () -> runs.isRunning(started.runId()));
        WorkingThread thread = new WorkingThread();
        working.put(run.id(), thread);
        long second = 1_000;                                                            // one interrupt can get lost, so it comes again every second
        ScheduledFuture<?> alarm = timer.scheduleAtFixedRate(thread::interrupt, budgetLimits.time().toMillis() + 50, second, TimeUnit.MILLISECONDS);
        log.info("Run started for business {} (free SQL: {})", question.scope().business().id(), sqlOn);     // never the question: it can hold personal data
        ReportAgent.Result result = null;
        RuntimeException problem = null;
        try {
            result = agent.answer(run, conversations.history(started.conversationId(), agentProperties.historyLength()));
        } catch (RuntimeException e) {
            problem = e;
        } finally {
            alarm.cancel(false);
            working.remove(run.id());
            thread.isOver();
        }
        if (result != null) {
            finish(run, result, answerKey);
        } else {
            fail(run, problem);
        }
    }

    private void finish(Run run, ReportAgent.Result result, String answerKey) {
        Answer answer = result.answer();
        boolean reusable = answerKey != null && result.complete() && answer.kind() == AnswerKind.ANSWER && answer.label() == Label.CERTIFIED && !run.periods().isEmpty();
        RunOutcome outcome = new RunOutcome(answer.kind(), answer.label(), result.draft(), json.writeValueAsString(answer), reusable ? answerKey : null,
                reusable ? storedAnswers.basisOf(run.periods(), run.scope(), run.today()) : null);
        if (!runs.finish(run.id(), outcome, costOf(run))) {
            runs.addCost(run.id(), costOf(run));                                        // stopped in the last moment
        }
        log.info("Run ended with {} ({}): {}", answer.kind(), answer.label(), costOf(run));
    }

    private void fail(Run run, RuntimeException problem) {
        FailureReason reason = stopping ? FailureReason.INTERRUPTED
                : run.budget().isUsed() ? FailureReason.LIMIT_REACHED
                : problem instanceof ModelUnavailable ? FailureReason.MODEL_UNAVAILABLE : FailureReason.INTERNAL;
        List<Block> tables = ReportAgent.tables(run);
        String answer = tables.isEmpty() ? null : json.writeValueAsString(Answer.of(run.id(), AnswerKind.ANSWER, run.label(), tables));
        if (!runs.fail(run.id(), reason, answer, costOf(run))) {
            runs.addCost(run.id(), costOf(run));                                        // the owner has stopped it
        } else if (reason == FailureReason.INTERNAL) {
            log.error("Run {} failed", run.id(), problem);
        } else {
            log.warn("Run {} ended without an answer: {}", run.id(), reason);
        }
    }

    private RunCost costOf(Run run) {
        Budget used = run.budget();
        return new RunCost(used.modelCalls(), used.inputTokens() + used.cacheWriteTokens(), used.cacheReadTokens(), used.outputTokens(), modelProperties.cost(used));
    }

    /** Runs whose copy of the application is gone. */
    @Scheduled(fixedDelayString = "PT1M")
    void endAbandonedRuns() {
        int ended = runs.failAbandoned(budgetLimits.time().plus(GRACE));
        if (ended > 0) {
            log.warn("{} abandoned runs were ended", ended);
        }
    }

    @PreDestroy
    void stop() throws InterruptedException {
        stopping = true;
        working.values().forEach(WorkingThread::interrupt);
        threads.shutdown();
        if (!threads.awaitTermination(5, TimeUnit.SECONDS)) {
            log.warn("Some questions did not end in time. The clean-up of another copy will end them");
        }
        timer.shutdownNow();
    }
}
