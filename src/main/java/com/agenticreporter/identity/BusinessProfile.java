package com.agenticreporter.identity;

import com.agenticreporter.calendar.CalendarSystem;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;

/**
 * The settings of one business.
 *
 * @param dayCutoff   the working day changes at this time of the night: at 01:30 it is still "yesterday"
 * @param historyDays how far back reports may look
 */
public record BusinessProfile(long id, String name, String amountUnit, ZoneId timeZone, Locale locale, CalendarSystem calendar, DayOfWeek weekStart,
                              LocalTime dayCutoff, int historyDays) {

    /** The working day of this business at a moment. */
    public LocalDate dayAt(Instant moment) {
        return moment.atZone(timeZone).minusNanos(dayCutoff.toNanoOfDay()).toLocalDate();
    }
}
