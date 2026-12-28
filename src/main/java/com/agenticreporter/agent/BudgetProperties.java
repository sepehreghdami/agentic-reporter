package com.agenticreporter.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** What one question may use (docs/ARCHITECTURE.md, "Limits"). */
@ConfigurationProperties("reporter.budget")
public record BudgetProperties(@DefaultValue("180s") Duration time, @DefaultValue("20") int modelCalls, @DefaultValue("40") int toolCalls,
                               @DefaultValue("16000") int outputTokens, @DefaultValue("30s") Duration queryTime) {
}
