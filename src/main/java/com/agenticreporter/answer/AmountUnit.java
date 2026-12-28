package com.agenticreporter.answer;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The unit in which the amounts of a business are stored. "Thousand toman" means that 14123 is 14,123,000 toman.
 *
 * @param size     how many units of the currency one stored unit is
 * @param currency finds the plain name of the currency in a text
 */
record AmountUnit(BigDecimal size, Pattern currency) {

    static AmountUnit of(String name) {
        String lower = name.toLowerCase(Locale.ROOT).strip();
        BigDecimal size = lower.startsWith("thousand") ? BigDecimal.valueOf(1_000) : lower.startsWith("million") ? BigDecimal.valueOf(1_000_000) : BigDecimal.ONE;
        String currency = lower.replaceFirst("^(thousand|million)\\s+", "");
        String words = switch (currency) {
            case "toman" -> "tomans?|تومان|تومن";
            case "rial" -> "rials?|ریال";
            case "euro" -> "euros?|€|یورو";
            case "dollar" -> "dollars?|\\$|دلار";
            default -> Pattern.quote(currency);
        };
        return new AmountUnit(size, Pattern.compile("(?iu)\\s*(?:" + words + ")"));
    }
}
