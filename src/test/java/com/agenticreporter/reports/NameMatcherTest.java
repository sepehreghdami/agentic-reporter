package com.agenticreporter.reports;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NameMatcherTest {

    private static final List<String> MENU = List.of("لاته", "آیس لاته", "کاپوچینو", "سیب‌زمینی سرخ‌کرده", "سالاد سزار", "Flat white");

    @ParameterizedTest
    @CsvSource({"پیش غذا, پیش‌غذا", "کيک, کیک", "ايس لاته, آیس لاته", "FLAT  WHITE, Flat white", "take-away, take away"})
    void readsDifferentSpellingsAsOneName(String typed, String name) {
        assertThat(NameMatcher.same(typed, name)).isTrue();
    }

    @Test
    void suggestsNamesThatLookAlike() {
        assertThat(NameMatcher.close("لته", MENU)).startsWith("لاته");
        assertThat(NameMatcher.close("سزار", MENU)).containsExactly("سالاد سزار");
        assertThat(NameMatcher.close("سیب زمینی", MENU)).containsExactly("سیب‌زمینی سرخ‌کرده");
        assertThat(NameMatcher.close("sushi", MENU)).isEmpty();
    }
}
