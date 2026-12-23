package com.agenticreporter.agent.tools;

import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.BusinessProfile;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DayFinderTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private final BusinessProfile business = business();

    private static BusinessProfile business() {
        BusinessProfile business = mock(BusinessProfile.class);
        when(business.calendar()).thenReturn(CalendarSystem.PERSIAN);
        return business;
    }

    @ParameterizedTest
    @CsvSource({"15 Azar, 2026-12-06", "۱۵ آذر, 2026-12-06", "15 آذر 1404, 2025-12-06", "1405-09-15, 2026-12-06", "5 December, 2026-12-05", "25 December, 2025-12-25",
            "2 Dey, 2025-12-23", "2026-12-06, 2026-12-06"})
    void findsTheLastSuchDay(String text, LocalDate expected) {
        assertThat(DayFinder.find(text, business, TODAY)).hasValueSatisfying(day -> assertThat(day).containsEntry("date", expected.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"latte", "31 Azar 1405", "1405-13-01", "45 December", "3 espressos"})
    void findsNothingInOtherTexts(String text) {
        assertThat(DayFinder.find(text, business, TODAY)).isEmpty();
    }
}
