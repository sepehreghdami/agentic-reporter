package com.agenticreporter.questions;

import com.agenticreporter.agent.DatesTable;
import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.Period;
import com.agenticreporter.questions.StoredAnswers.Basis;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class StoredAnswersTest {

    private static final BusinessProfile BUSINESS = new BusinessProfile(2, "Restaurant Two", "thousand toman", ZoneId.of("Asia/Tehran"), Locale.ENGLISH,
            CalendarSystem.GREGORIAN, DayOfWeek.MONDAY, LocalTime.of(3, 0), 800);

    @ParameterizedTest(name = "{4}: {0}, period {1} to {2}, asked again on {3}")
    @CsvSource({
            "2026-12-03, 2026-11-01, 2026-11-30, 2026-12-04, true",         // last month, still the same
            "2026-12-03, 2026-11-01, 2026-11-30, 2027-01-02, false",        // last month is December now
            "2026-12-03, 2026-12-02, 2026-12-02, 2026-12-03, true",         // yesterday, on the same day
            "2026-12-03, 2026-12-02, 2026-12-02, 2026-12-04, false",        // yesterday is another day
            "2026-12-03, 2026-11-05, 2026-11-09, 2026-12-03, true",         // days without a name, on the same day
            "2026-12-03, 2026-11-05, 2026-11-09, 2026-12-04, false",
            "2026-12-21, 2026-12-14, 2026-12-20, 2026-12-22, false",        // Monday: last week and the last 7 days are the same. Tuesday: not any more
            "2026-12-22, 2026-12-14, 2026-12-20, 2026-12-23, true",         // Tuesday: it can only have been last week
            "2026-12-22, 2026-12-01, 2026-12-22, 2026-12-23, false"})       // this month so far
    void isUsedOnlyWhileTheWordsMeanTheSameDays(LocalDate answeredOn, LocalDate from, LocalDate to, LocalDate today, boolean expected) {
        Basis basis = new Basis(answeredOn, List.of(new Basis.Used(from, to, DatesTable.of(BUSINESS, answeredOn).wordsFor(new Period(from, to)), "1/1")));

        assertThat(StoredAnswers.meansTheSameDays(basis, BUSINESS, today)).isEqualTo(expected);
    }
}
