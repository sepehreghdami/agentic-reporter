package com.agenticreporter.calendar;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.OffsetDateTime;

/**
 * Both are empty in production. In development the clock stands still, so that "yesterday" always is the same day of the
 * sample data.
 *
 * @param fixedAt   "now" for the whole application
 * @param dataUntil the moment at which the data ends
 */
@ConfigurationProperties("reporter.clock")
public record ClockProperties(OffsetDateTime fixedAt, OffsetDateTime dataUntil) {
}
