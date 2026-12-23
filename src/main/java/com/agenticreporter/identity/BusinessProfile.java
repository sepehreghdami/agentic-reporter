package com.agenticreporter.identity;

import com.agenticreporter.calendar.CalendarSystem;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.Locale;

/** The settings of one business (table {@code tenant}). */
public record BusinessProfile(long id, String name, String amountUnit, ZoneId timeZone, Locale locale,
                              CalendarSystem calendar, DayOfWeek weekStart, int historyDays) {
}
