package com.agenticreporter.pack.shop.sampledata;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Sample data for development.
 *
 * @param from     the first day of the data. The data of a day does not depend on it.
 * @param until    the moment at which the data ends
 * @param username the database user of the shop system, the only one that may write business data
 */
@ConfigurationProperties("reporter.sample-data")
record SampleDataProperties(LocalDate from, OffsetDateTime until, @DefaultValue("20261222") long seed, String url, String username, String password) {
}
