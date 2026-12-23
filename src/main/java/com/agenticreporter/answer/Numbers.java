package com.agenticreporter.answer;

import java.math.BigDecimal;

final class Numbers {

    private Numbers() {
    }

    /** 12.50, 12.5 and 1.25E+1 are equal only in this form. */
    static BigDecimal withoutZeros(BigDecimal number) {
        BigDecimal stripped = number.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
