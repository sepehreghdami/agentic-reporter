package com.agenticreporter.agent.tools;

import com.agenticreporter.calendar.BusinessDates;
import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.NameMatcher;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the day for "15 Azar", "۱۵ آذر ۱۴۰۵" or "1405-09-15". Without a year it is the last such day that is not in the future. */
final class DayFinder {

    private static final Pattern DAY_AND_MONTH = Pattern.compile("(\\d{1,2})\\s+(\\p{L}+)(?:\\s+(\\d{4}))?");
    private static final List<Locale> LANGUAGES = List.of(Locale.ENGLISH, Locale.forLanguageTag("fa"));

    private DayFinder() {
    }

    static Optional<Map<String, String>> find(String text, BusinessProfile business, LocalDate today) {
        String latin = withLatinDigits(text);
        Optional<LocalDate> day = BusinessDates.parse(latin);
        Matcher words = DAY_AND_MONTH.matcher(latin);
        if (day.isEmpty() && words.find()) {
            day = Arrays.stream(CalendarSystem.values()).flatMap(calendar -> find(words, calendar, today).stream()).findFirst();
        }
        return day.map(found -> describe(found, business));
    }

    private static Optional<LocalDate> find(Matcher words, CalendarSystem calendar, LocalDate today) {
        int month = monthOf(words.group(2), calendar);
        if (month == 0) {
            return Optional.empty();
        }
        int dayOfMonth = Integer.parseInt(words.group(1));
        if (words.group(3) != null) {
            return calendar.dayOf(Integer.parseInt(words.group(3)), month, dayOfMonth);
        }
        int year = calendar.monthOf(today).year();
        Optional<LocalDate> thisYear = calendar.dayOf(year, month, dayOfMonth);
        return thisYear.isPresent() && !thisYear.get().isAfter(today) ? thisYear : calendar.dayOf(year - 1, month, dayOfMonth);
    }

    private static int monthOf(String word, CalendarSystem calendar) {
        for (Locale language : LANGUAGES) {
            List<String> names = calendar.monthNames(language);
            for (int i = 0; i < names.size(); i++) {
                if (NameMatcher.same(names.get(i), word)) {
                    return i + 1;
                }
            }
        }
        return 0;
    }

    private static Map<String, String> describe(LocalDate day, BusinessProfile business) {
        Map<String, String> found = new LinkedHashMap<>();
        found.put("date", day.toString());
        found.put("weekday", day.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        if (business.calendar() != CalendarSystem.GREGORIAN) {
            found.put("in_the_business_calendar", business.calendar().format(day, "d MMMM yyyy", Locale.ENGLISH));
        }
        return found;
    }

    private static String withLatinDigits(String text) {
        return text.chars().map(c -> Character.isDigit(c) ? '0' + Character.digit(c, 10) : c)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }
}
