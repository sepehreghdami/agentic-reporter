package com.agenticreporter.limits;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/** What users and businesses may use (docs/ARCHITECTURE.md, "Limits"). */
@ConfigurationProperties("reporter.limits")
public record LimitProperties(@DefaultValue("10") int questionsPerMinute, @DefaultValue("60") int reportCallsPerMinute, @DefaultValue("2") int runningPerBusiness,
                              @DefaultValue("200") int questionsPerDay, @DefaultValue("10") BigDecimal dollarsPerDay, @DefaultValue("20") int runningPerCopy) {
}
