package com.agenticreporter.agent;

import com.agenticreporter.reports.Period;

/** @param state the fingerprint of the data of this period, read directly before the report */
public record UsedPeriod(Period period, String state) {
}
