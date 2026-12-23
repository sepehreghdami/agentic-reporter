package com.agenticreporter.conversation;

import java.math.BigDecimal;

/** The questions of one business that need the model: how many run now, how many there were today and what they have cost. */
public record BusinessUsage(int running, int questionsToday, BigDecimal dollarsToday) {
}
