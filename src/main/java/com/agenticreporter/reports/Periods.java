package com.agenticreporter.reports;

import java.time.LocalDate;

/** The period of a report, and the period to compare it with, if there is one. */
public record Periods(Period main, Period comparison) {

    public static Periods checked(LocalDate from, LocalDate to, LocalDate compareFrom, LocalDate compareTo, int maxDays) {
        Period main = new Period(from, to).atMost(maxDays);
        boolean compared = compareFrom != null || compareTo != null;
        return new Periods(main, compared ? new Period(compareFrom, compareTo).atMost(maxDays) : null);
    }

    public boolean compared() {
        return comparison != null;
    }
}
