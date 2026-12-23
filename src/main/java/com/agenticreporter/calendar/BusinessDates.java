package com.agenticreporter.calendar;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads a date such as 2026-12-21 or 1405-09-30. The year alone shows which calendar is meant. */
public final class BusinessDates {

    private static final Pattern DATE = Pattern.compile("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})");
    private static final int FIRST_GREGORIAN_YEAR = 1700;

    private BusinessDates() {
    }

    public static Optional<LocalDate> parse(String text) {
        Matcher date = DATE.matcher(text.strip());
        if (!date.matches()) {
            return Optional.empty();
        }
        int year = Integer.parseInt(date.group(1));
        int month = Integer.parseInt(date.group(2));
        int day = Integer.parseInt(date.group(3));
        if (year < FIRST_GREGORIAN_YEAR) {
            return month < 1 || month > 12 ? Optional.empty() : CalendarSystem.PERSIAN.dayOf(year, month, day);
        }
        try {
            return Optional.of(LocalDate.of(year, month, day));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
