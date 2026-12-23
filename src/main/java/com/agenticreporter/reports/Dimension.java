package com.agenticreporter.reports;

import com.agenticreporter.calendar.CalendarMonth;
import com.agenticreporter.identity.BusinessProfile;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Something that a report can be grouped by.
 *
 * @param sql      the value that names the group
 * @param position a number that puts the groups in their natural order, or null if they have none. For days, weeks and months it
 *                 counts from the beginning of the period, so that a comparison puts the first day beside the first day
 * @param origin   the parameter of the position: where the counting begins
 */
public record Dimension(String name, String sql, ColumnKind kind, String position, BiFunction<BusinessProfile, LocalDate, List<Object>> origin, boolean inTime) {

    public static final Dimension DAY = inTime("day", "business_date", "business_date - ?::date", (business, from) -> List.of(from));

    public static final Dimension WEEK = inTime("week", "week_start", "(week_start - ?::date) / 7",
            (business, from) -> List.of(from.with(TemporalAdjusters.previousOrSame(business.weekStart()))));

    public static final Dimension MONTH = new Dimension("month", "month_label", ColumnKind.TEXT,
            "split_part(month_label, '-', 1)::int * 12 + split_part(month_label, '-', 2)::int - ?::int", Dimension::firstMonth, true);

    public static final Dimension WEEKDAY = new Dimension("weekday",
            "(ARRAY['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'])[weekday]", ColumnKind.TEXT,
            "(weekday - ?::int + 7) % 7", (business, from) -> List.of(business.weekStart().getValue()), false);

    /** The hours after midnight belong to the evening before, so they come last. */
    public static final Dimension HOUR = new Dimension("hour", "hour_of_day", ColumnKind.NUMBER,
            "(hour_of_day - ?::int + 24) % 24", (business, from) -> List.of(business.dayCutoff().getHour()), false);

    public static Dimension text(String column) {
        return new Dimension(column, column, ColumnKind.TEXT, null, (business, from) -> List.of(), false);
    }

    private static Dimension inTime(String name, String sql, String position, BiFunction<BusinessProfile, LocalDate, List<Object>> origin) {
        return new Dimension(name, sql, ColumnKind.DATE, position, origin, true);
    }

    private static List<Object> firstMonth(BusinessProfile business, LocalDate from) {
        CalendarMonth month = business.calendar().monthOf(from);
        return List.of(month.year() * 12 + month.month());
    }
}
