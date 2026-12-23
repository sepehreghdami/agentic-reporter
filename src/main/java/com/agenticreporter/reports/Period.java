package com.agenticreporter.reports;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Some days, the first and the last included. */
public record Period(LocalDate from, LocalDate to) {

    public Period {
        if (from == null || to == null) {
            throw new ReportException(ReportError.INVALID_INPUT, "A period needs a first and a last day");
        }
        if (from.isAfter(to)) {
            throw new ReportException(ReportError.INVALID_INPUT, "The first day, %s, is after the last day, %s".formatted(from, to));
        }
    }

    public long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    public boolean contains(LocalDate day) {
        return !day.isBefore(from) && !day.isAfter(to);
    }

    public Period atMost(int maxDays) {
        if (days() > maxDays) {
            throw new ReportException(ReportError.RANGE_TOO_LONG,
                    "%s to %s are %d days. This report covers at most %d days per call".formatted(from, to, days(), maxDays));
        }
        return this;
    }
}
