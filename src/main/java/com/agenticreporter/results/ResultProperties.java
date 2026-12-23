package com.agenticreporter.results;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** @param keep how long the tables of old answers can be opened */
@ConfigurationProperties("reporter.results")
public record ResultProperties(@DefaultValue("30d") Duration keep) {
}
