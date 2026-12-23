package com.agenticreporter.questions;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionTextTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "How much did we sell yesterday? | how much did we sell  yesterday",
            "Yesterday’s revenue | yesterday's revenue!",
            "دیروز چقدر فروختیم؟ | ديروز چقدر فروختيم",
            "پرفروش‌ترین محصولات | پرفروش ترین محصولات",
            "فروش ۳۰ روز اخیر | فروش 30 روز اخیر"})
    void isTheSameQuestion(String one, String other) {
        assertThat(QuestionText.normalize(one)).isEqualTo(QuestionText.normalize(other));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Sales yesterday | Sales yesterday in North",
            "Orders over 1.5 | Orders over 15",
            "Orders < 100 | Orders > 100",
            "Growth of 5% | Growth of 5"})
    void isAnotherQuestion(String one, String other) {
        assertThat(QuestionText.normalize(one)).isNotEqualTo(QuestionText.normalize(other));
    }
}
