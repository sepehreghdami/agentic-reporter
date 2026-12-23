package com.agenticreporter.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param defaultPeriodDays the period for a question that names none
 * @param historyLength     how many earlier questions and answers of the conversation the model gets
 */
@ConfigurationProperties("reporter.agent")
public record AgentProperties(@DefaultValue("30") int defaultPeriodDays, @DefaultValue("6") int historyLength) {
}
