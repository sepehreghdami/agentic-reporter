package com.agenticreporter.identity;

import com.agenticreporter.calendar.CalendarSystem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessProfileTest {

    private static final BusinessProfile BUSINESS = new BusinessProfile(1, "Night shop", "toman", ZoneId.of("Asia/Tehran"), Locale.of("fa"),
            CalendarSystem.PERSIAN, DayOfWeek.SATURDAY, LocalTime.of(4, 0), 800);

    @ParameterizedTest
    @CsvSource({"2026-12-22T09:30:00+03:30, 2026-12-22", "2026-12-22T01:30:00+03:30, 2026-12-21", "2026-12-22T04:00:00+03:30, 2026-12-22", "2026-12-21T23:00:00Z, 2026-12-21"})
    void countsTheNightForTheDayBefore(OffsetDateTime moment, LocalDate day) {
        assertThat(BUSINESS.dayAt(moment.toInstant())).isEqualTo(day);
    }
}
