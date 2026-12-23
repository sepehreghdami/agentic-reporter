package com.agenticreporter.agent;

import org.springframework.ai.chat.metadata.Usage;

import java.time.Duration;
import java.util.function.LongSupplier;

/** Counts what a question has used. At three quarters the model is told to write its answer, at the end the run stops. */
public final class Budget {

    private static final double NEARLY = 0.75;

    private final BudgetProperties limits;
    private final LongSupplier nanoTime;
    private final long begin;
    private long queryNanos;
    private int modelCalls;
    private int toolCalls;
    private long inputTokens;
    private long cacheReadTokens;
    private long cacheWriteTokens;
    private long outputTokens;

    public Budget(BudgetProperties limits) {
        this(limits, System::nanoTime);
    }

    Budget(BudgetProperties limits, LongSupplier nanoTime) {
        this.limits = limits;
        this.nanoTime = nanoTime;
        this.begin = nanoTime.getAsLong();
    }

    void countModelCall() {
        modelCalls++;
    }

    void add(Usage usage) {
        inputTokens += value(usage.getPromptTokens());
        cacheReadTokens += value(usage.getCacheReadInputTokens());
        cacheWriteTokens += value(usage.getCacheWriteInputTokens());
        outputTokens += value(usage.getCompletionTokens());
    }

    void countToolCall() {
        toolCalls++;
    }

    void addQueryTime(Duration time) {
        queryNanos += time.toNanos();
    }

    boolean isNearlyUsed() {
        return usedShare() >= NEARLY;
    }

    public boolean isUsed() {
        return usedShare() >= 1;
    }

    private double usedShare() {
        double time = share(nanoTime.getAsLong() - begin, limits.time().toNanos());
        double queries = share(queryNanos, limits.queryTime().toNanos());
        double calls = Math.max(share(modelCalls, limits.modelCalls()), share(toolCalls, limits.toolCalls()));
        return Math.max(Math.max(time, queries), Math.max(calls, share(outputTokens, limits.outputTokens())));
    }

    private static double share(double used, double limit) {
        return used / limit;
    }

    private static long value(Number number) {
        return number == null ? 0 : number.longValue();
    }

    public int modelCalls() {
        return modelCalls;
    }

    public long inputTokens() {
        return inputTokens;
    }

    public long cacheReadTokens() {
        return cacheReadTokens;
    }

    public long cacheWriteTokens() {
        return cacheWriteTokens;
    }

    public long outputTokens() {
        return outputTokens;
    }
}
