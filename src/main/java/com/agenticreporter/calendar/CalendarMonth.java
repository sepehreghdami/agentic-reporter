package com.agenticreporter.calendar;

import java.time.LocalDate;

/** One month of a calendar, with its first and last day. */
public record CalendarMonth(int year, int month, LocalDate start, LocalDate end) {

    /** 2026-12 or 1405-09, as in the column {@code month_label} of the views. */
    public String label() {
        return "%04d-%02d".formatted(year, month);
    }
}
