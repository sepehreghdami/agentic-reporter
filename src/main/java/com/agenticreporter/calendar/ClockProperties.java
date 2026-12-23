package com.agenticreporter.calendar;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.OffsetDateTime;

/** @param fixedAt empty in production. In development the clock stands still, so that "yesterday" always is the same day of the mock data. */
@ConfigurationProperties("reporter.clock")
public record ClockProperties(OffsetDateTime fixedAt) {
}
