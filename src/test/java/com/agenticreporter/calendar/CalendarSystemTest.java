package com.agenticreporter.calendar;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static com.agenticreporter.calendar.CalendarSystem.GREGORIAN;
import static com.agenticreporter.calendar.CalendarSystem.PERSIAN;
import static org.assertj.core.api.Assertions.assertThat;

class CalendarSystemTest {

    @ParameterizedTest
    @CsvSource({
            "2026-12-21, 1405-09, 2026-11-22, 2026-12-21",      // the last day of Azar
            "2026-12-22, 1405-10, 2026-12-22, 2027-01-20",      // the first day of Dey
            "2026-03-21, 1405-01, 2026-03-21, 2026-04-20",      // Nowruz
            "2025-03-20, 1403-12, 2025-02-19, 2025-03-20",      // 30 Esfand of a leap year
            "2026-03-20, 1404-12, 2026-02-20, 2026-03-20"})     // 29 Esfand of a common year
    void knowsThePersianMonths(LocalDate day, String label, LocalDate start, LocalDate end) {
        CalendarMonth month = PERSIAN.monthOf(day);

        assertThat(month.label()).isEqualTo(label);
        assertThat(month.start()).isEqualTo(start);
        assertThat(month.end()).isEqualTo(end);
    }

    @Test
    void agreesWithJavaOnTheGregorianMonths() {
        for (LocalDate day = LocalDate.of(2015, 1, 1); day.getYear() <= 2040; day = day.plusDays(1)) {
            CalendarMonth month = GREGORIAN.monthOf(day);
            assertThat(month.start()).isEqualTo(day.withDayOfMonth(1));
            assertThat(month.end()).isEqualTo(day.withDayOfMonth(day.lengthOfMonth()));
        }
    }

    @Test
    void leavesNoGapBetweenTwoPersianMonths() {
        LocalDate day = LocalDate.of(2015, 1, 1);
        while (day.getYear() <= 2040) {
            CalendarMonth month = PERSIAN.monthOf(day);
            LocalDate next = month.end().plusDays(1);
            assertThat(PERSIAN.monthOf(next).start()).isEqualTo(next);
            day = next;
        }
    }
}
