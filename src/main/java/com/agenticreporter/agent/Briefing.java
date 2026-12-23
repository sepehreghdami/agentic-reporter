package com.agenticreporter.agent;

import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.DataTime;
import com.agenticreporter.reports.NameDirectory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** The part of the guide about one business, one user and today. Java writes it anew for every question. */
@Component
class Briefing {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final DataTime dataTime;
    private final NameDirectory names;
    private final AgentProperties properties;

    Briefing(DataTime dataTime, NameDirectory names, AgentProperties properties) {
        this.dataTime = dataTime;
        this.names = names;
        this.properties = properties;
    }

    String of(AccessScope scope, LocalDate today) {
        BusinessProfile business = scope.business();
        CalendarSystem calendar = business.calendar();
        ZonedDateTime now = dataTime.now(business);
        List<String> lines = new java.util.ArrayList<>();
        lines.add("## This business");
        lines.add("%s. Branches that this user may see: %s. Amounts are in %s. This user %s see costs and margins.".formatted(
                business.name(), branches(scope), business.amountUnit(), scope.seesCosts() ? "may" : "may not"));
        lines.add("Now: %s, %s, %s. Data until %s. Calendar: %s. The week starts on %s.".formatted(
                day(calendar, today), now.format(TIME), business.timeZone(), dataTime.dataUntil(business).format(TIME), DatesTable.name(calendar),
                business.weekStart().getDisplayName(TextStyle.FULL, Locale.ENGLISH)));
        if (calendar != CalendarSystem.GREGORIAN) {
            lines.add("Write dates in the %s calendar, exactly as results show them in brackets. Never convert a date yourself: use this table or lookup. The tools take both kinds of dates (2026-12-21 or 1405-09-30); SQL takes only the first kind."
                    .formatted(DatesTable.name(calendar)));
        }
        lines.add("If the question names no period, use the last %d days and say so.".formatted(properties.defaultPeriodDays()));
        lines.add("");
        lines.add(DatesTable.of(business, today).asMarkdown(calendar));
        lines.add("");
        lines.add("The data that this user may see starts on %s at the earliest.".formatted(scope.firstVisibleDay()));
        return String.join("\n", lines);
    }

    private String branches(AccessScope scope) {
        return names.all(scope).stream().filter(entry -> entry.kind().equals("branch")).map(NameDirectory.Entry::name).distinct().collect(Collectors.joining(", "));
    }

    private static String day(CalendarSystem calendar, LocalDate today) {
        String weekday = today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String gregorian = CalendarSystem.GREGORIAN.format(today, "d MMMM yyyy", Locale.ENGLISH);
        return calendar == CalendarSystem.GREGORIAN ? weekday + " " + gregorian : "%s %s (%s)".formatted(weekday, calendar.format(today, "d MMMM yyyy", Locale.ENGLISH), gregorian);
    }
}
