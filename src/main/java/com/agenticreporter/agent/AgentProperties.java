package com.agenticreporter.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param defaultPeriodDays the period for a question that names none
 * @param historyLength     how many earlier questions and answers of the conversation the model gets
 * @param answerVersion     must grow when a ready-made report calculates something in another way. Older answers are then not used again
 */
@ConfigurationProperties("reporter.agent")
public record AgentProperties(@DefaultValue("30") int defaultPeriodDays, @DefaultValue("6") int historyLength, @DefaultValue("1") int answerVersion) {
}
