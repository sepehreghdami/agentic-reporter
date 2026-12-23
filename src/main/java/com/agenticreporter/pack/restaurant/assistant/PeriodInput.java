package com.agenticreporter.pack.restaurant.assistant;

import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.agent.UsedPeriod;
import com.agenticreporter.calendar.BusinessDates;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.DataState;
import com.agenticreporter.reports.Period;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** What the inputs of all ready-made reports have in common. The model writes dates as texts, in one of two calendars. */
interface PeriodInput extends ToolInput {

    String from();

    String to();

    default String compareFrom() {
        return null;
    }

    default String compareTo() {
        return null;
    }

    static LocalDate day(String name, String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return BusinessDates.parse(text).orElseThrow(() -> new ReportException(ReportError.INVALID_INPUT, name + " must be an existing date such as 2026-12-21 or 1405-09-30"));
    }

    /** Read before the report runs: a change in between then leads to one unnecessary new answer, never to an old figure. */
    default List<UsedPeriod> usedPeriods(DataState dataState, AccessScope scope) {
        List<UsedPeriod> used = new ArrayList<>();
        Period main = new Period(day("from", from()), day("to", to()));
        used.add(new UsedPeriod(main, dataState.of(main, scope)));
        LocalDate first = day("compare_from", compareFrom());
        LocalDate last = day("compare_to", compareTo());
        if (first != null && last != null) {
            Period comparison = new Period(first, last);
            used.add(new UsedPeriod(comparison, dataState.of(comparison, scope)));
        }
        return used;
    }
}
