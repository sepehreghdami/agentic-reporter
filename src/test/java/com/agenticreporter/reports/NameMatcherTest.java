package com.agenticreporter.reports;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NameMatcherTest {

    private static final List<String> PRODUCTS = List.of("ماوس", "پد ماوس", "کیبورد", "کارت حافظه‌ی دوربین", "هدفون نویزگیر", "Smart watch");

    @ParameterizedTest
    @CsvSource({"کتاب خوان, کتاب‌خوان", "کيف, کیف", "اسپيکر, اسپیکر", "ايينه, آیینه", "SMART  WATCH, Smart watch", "e-reader, e reader"})
    void readsDifferentSpellingsAsOneName(String typed, String name) {
        assertThat(NameMatcher.same(typed, name)).isTrue();
    }

    @Test
    void suggestsNamesThatLookAlike() {
        assertThat(NameMatcher.close("موس", PRODUCTS)).startsWith("ماوس");
        assertThat(NameMatcher.close("نویزگیر", PRODUCTS)).containsExactly("هدفون نویزگیر");
        assertThat(NameMatcher.close("کارت حافظه", PRODUCTS)).containsExactly("کارت حافظه‌ی دوربین");
        assertThat(NameMatcher.close("sushi", PRODUCTS)).isEmpty();
    }
}
