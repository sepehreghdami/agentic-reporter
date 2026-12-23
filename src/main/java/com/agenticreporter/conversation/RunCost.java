package com.agenticreporter.conversation;

import java.math.BigDecimal;

/** What a run has used of the model. */
public record RunCost(int modelCalls, long inputTokens, long cachedTokens, long outputTokens, BigDecimal dollars) {

    public static final RunCost NONE = new RunCost(0, 0, 0, 0, BigDecimal.ZERO);
}
