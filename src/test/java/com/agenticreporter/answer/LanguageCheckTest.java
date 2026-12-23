package com.agenticreporter.answer;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LanguageCheckTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Why did sales drop last week?      | فروش هفته‌ی گذشته ۲۰٫۴٪ کم شد. افت بیشتر در شعبه‌ی شمال بود. | false
            چرا فروش هفته‌ی گذشته کم شد؟       | Sales went down by 20.4%, mostly in North.                   | false
            Why did sales drop last week?      | Sales went down by 20.4%, mostly in شمال.                    | true
            What sells best?                   | Best are سیب‌زمینی سرخ‌کرده and سالاد سزار.                  | true
            چرا فروش هفته‌ی گذشته کم شد؟       | فروش ۲۰٫۴٪ کم شد. Excel هم هست.                              | true
            SQL?                               | بله، می‌توانم گزارش بسازم.                                   | true
            Why did sales drop last week?      | {{table:r1}}                                                 | true
            Сколько мы вчера продали?          | Sales were 110,822.                                          | true
            """)
    void comparesTheLettersOfQuestionAndAnswer(String question, String answer, boolean same) {
        assertThat(LanguageCheck.isInTheScriptOf(question, answer)).isEqualTo(same);
    }
}
