package com.agenticreporter.answer;

import com.agenticreporter.answer.NumberReader.Found;
import com.agenticreporter.reports.ColumnKind;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Compares the numbers in an answer with the results of the question (docs/ARCHITECTURE.md, "The number check"). A wrong number is worse
 * than no answer. The check proves where a number comes from, not that it means what the sentence says.
 */
public final class NumberCheck {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1_000);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);
    private static final BigDecimal BILLION = BigDecimal.valueOf(1_000_000_000);
    private static final BigDecimal SMALL_COUNT = BigDecimal.TEN;
    private static final BigDecimal MOST_ROUNDING = new BigDecimal("0.01");
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private static final Pattern PERCENT = Pattern.compile("(?iu)^\\s*(?:%|درصد|واحد درصد|percent|per cent)");
    private static final Pattern THOUSANDS = Pattern.compile("(?iu)^\\s*(?:هزار|thousand|k\\b)");
    private static final Pattern MILLIONS = Pattern.compile("(?iu)^\\s*(?:میلیون|million|m\\b)");
    private static final Pattern BILLIONS = Pattern.compile("(?iu)^\\s*(?:میلیارد|billion|bn\\b)");
    /** A small number before one of these words is a figure and not just "both of the 2 branches". */
    private static final Pattern UNIT = Pattern.compile("(?iu)^\\s*(?:%|درصد|هزار|میلیون|میلیارد|سفارش|عدد|تومان|percent|thousand|million|billion|orders?|toman|euros?|€|pieces)");

    private NumberCheck() {
    }

    /** @return the numbers that stand in no result, each with a few words around it. Empty if all is well */
    public static List<String> unknownNumbers(String answer, Evidence evidence) {
        return NumberReader.numbersOf(answer).stream().filter(number -> !isKnown(number, evidence)).map(Found::around).toList();
    }

    private static boolean isKnown(Found number, Evidence evidence) {
        if (PERCENT.matcher(number.after()).find()) {
            return evidence.percentages().stream().anyMatch(exact -> isSamePercentage(number, exact));
        }
        return evidence.knows(number.value())
                || isSmallCount(number)
                || evidence.figures().stream().anyMatch(cell -> factors(number.after(), cell.kind(), evidence.unit()).anyMatch(factor -> isRounded(number, cell.value(), factor)));
    }

    private static boolean isSmallCount(Found number) {
        return number.decimals() == 0 && number.value().compareTo(SMALL_COUNT) <= 0 && !UNIT.matcher(number.after()).find();
    }

    /**
     * What one unit in the text is worth, in units of the cell. "3.57 billion toman" with amounts in thousand toman: a
     * billion is 1,000,000 of them. In a query of the model it is not known whether a number is an amount, so both are possible.
     */
    private static Stream<BigDecimal> factors(String after, ColumnKind kind, AmountUnit unit) {
        BigDecimal word = THOUSANDS.matcher(after).find() ? THOUSAND : MILLIONS.matcher(after).find() ? MILLION : BILLIONS.matcher(after).find() ? BILLION : null;
        if (word == null) {
            boolean plainCurrency = unit.currency().matcher(after).lookingAt();                 // 14,123,000 toman
            return Stream.of(plainCurrency && kind == ColumnKind.AMOUNT ? inUnits(BigDecimal.ONE, unit) : BigDecimal.ONE);
        }
        return kind == ColumnKind.AMOUNT ? Stream.of(inUnits(word, unit)) : Stream.of(word, inUnits(word, unit));
    }

    private static BigDecimal inUnits(BigDecimal value, AmountUnit unit) {
        return value.movePointLeft(unit.size().precision() - 1);
    }

    private static boolean isSamePercentage(Found number, BigDecimal exact) {
        boolean wholeNumber = number.decimals() == 0 && difference(number, exact, BigDecimal.ONE).compareTo(HALF) <= 0;
        return wholeNumber || isRounded(number, exact, BigDecimal.ONE);
    }

    /** Rounded correctly to the digits that the text shows, and by at most 1% of the value. */
    private static boolean isRounded(Found number, BigDecimal exact, BigDecimal factor) {
        BigDecimal difference = difference(number, exact, factor);
        if (difference.signum() == 0) {
            return true;
        }
        BigDecimal halfOfLastDigit = HALF.movePointLeft(number.decimals()).movePointRight(trailingZeros(number.text())).multiply(factor);
        return difference.compareTo(halfOfLastDigit) <= 0 && difference.compareTo(exact.multiply(MOST_ROUNDING)) <= 0;
    }

    private static BigDecimal difference(Found number, BigDecimal exact, BigDecimal factor) {
        return number.value().multiply(factor).subtract(exact).abs();
    }

    /** 840,000 may be a rounded 839,965. The zeros at the end of a whole number may be the result of rounding. */
    private static int trailingZeros(String digits) {
        return digits.contains(".") ? 0 : digits.length() - digits.replaceAll("0+$", "").length();
    }
}
