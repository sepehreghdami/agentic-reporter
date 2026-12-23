package com.agenticreporter.agent;

import com.agenticreporter.calendar.CalendarMonth;
import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.Period;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * What "last week" or "this month" means today for one business, in its calendar and with its first day of the week. A model
 * would easily calculate this wrong.
 */
public record DatesTable(List<Row> rows) {

    /** @param words    as an owner says it
     *  @param inWords the period in the calendar of the business */
    public record Row(String words, Period period, String inWords) {
    }

    private static final String DAY = "d MMMM yyyy";

    public static DatesTable of(BusinessProfile business, LocalDate today) {
        CalendarSystem calendar = business.calendar();
        LocalDate week = today.with(TemporalAdjusters.previousOrSame(business.weekStart()));
        CalendarMonth month = calendar.monthOf(today);
        CalendarMonth last = calendar.monthOf(month.start().minusDays(1));
        CalendarMonth beforeLast = calendar.monthOf(last.start().minusDays(1));
        LocalDate yesterday = today.minusDays(1);
        List<Row> rows = new ArrayList<>();
        rows.add(row(calendar, "today (not over)", today, today));
        rows.add(row(calendar, "yesterday", yesterday, yesterday));
        rows.add(row(calendar, "this week so far", week, today));
        rows.add(row(calendar, "last week", week.minusDays(7), week.minusDays(1)));
        rows.add(row(calendar, "the week before last", week.minusDays(14), week.minusDays(8)));
        rows.add(row(calendar, "this month so far", month.start(), today));
        if (month.start().isBefore(today)) {
            rows.add(row(calendar, "this month, complete days", month.start(), yesterday));
            LocalDate sameDay = last.start().plusDays(yesterday.toEpochDay() - month.start().toEpochDay());
            rows.add(row(calendar, "the same days of last month", last.start(), sameDay.isAfter(last.end()) ? last.end() : sameDay));
        }
        rows.add(month(calendar, "last month", last));
        rows.add(month(calendar, "the month before last", beforeLast));
        rows.add(row(calendar, "this year so far", firstDayOfYear(calendar, month), today));
        rows.add(row(calendar, "last 7 days", today.minusDays(7), yesterday));
        rows.add(row(calendar, "last 30 days", today.minusDays(30), yesterday));
        return new DatesTable(List.copyOf(rows));
    }

    /** The words of all rows with exactly these days. */
    public List<String> wordsFor(Period period) {
        return rows.stream().filter(row -> row.period().equals(period)).map(Row::words).toList();
    }

    /** The days that belong to the words today, for example to "last month". */
    public Optional<Period> periodFor(String words) {
        return rows.stream().filter(row -> row.words().equals(words)).map(Row::period).findFirst();
    }

    String asMarkdown(CalendarSystem calendar) {
        boolean another = calendar != CalendarSystem.GREGORIAN;
        String head = another ? "| Words | From | To | In the %s calendar |\n|---|---|---|---|\n".formatted(name(calendar)) : "| Words | From | To |\n|---|---|---|\n";
        return head + rows.stream().map(row -> "| %s | %s | %s |".formatted(row.words(), row.period().from(), row.period().to()) + (another ? " " + row.inWords() + " |" : ""))
                .collect(Collectors.joining("\n"));
    }

    static String name(CalendarSystem calendar) {
        return calendar.name().charAt(0) + calendar.name().substring(1).toLowerCase(Locale.ROOT);
    }

    private static LocalDate firstDayOfYear(CalendarSystem calendar, CalendarMonth month) {
        return calendar.dayOf(month.year(), 1, 1).orElseThrow();
    }

    private static Row row(CalendarSystem calendar, String words, LocalDate from, LocalDate to) {
        String first = calendar.format(from, DAY, Locale.ENGLISH);
        return new Row(words, new Period(from, to), from.equals(to) ? first : first + " to " + calendar.format(to, DAY, Locale.ENGLISH));
    }

    private static Row month(CalendarSystem calendar, String words, CalendarMonth month) {
        return new Row(words, new Period(month.start(), month.end()), calendar.format(month.start(), "MMMM yyyy", Locale.ENGLISH) + ", month_label " + month.label());
    }
}
