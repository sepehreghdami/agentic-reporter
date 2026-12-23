package com.agenticreporter.questions;

import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Period;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;
import org.springframework.context.MessageSource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fills a prepared sentence: {period}, {unit} and the columns of the first row, such as {sales}. */
record Sentence(Locale locale, BusinessProfile business, MessageSource texts) {

    /** Not the places of tables and charts, which have two brackets. */
    private static final Pattern PLACE = Pattern.compile("(?<!\\{)\\{(\\w+)}(?!})");
    private static final String NOTHING = "–";
    /** Keeps the sign and the % at their number, also between Persian words. */
    private static final String LEFT_TO_RIGHT = "\u2066%s\u2069";
    private static final BigDecimal LARGE = BigDecimal.valueOf(100);

    static String unitKey(BusinessProfile business) {
        return "unit." + business.amountUnit().replace(' ', '_');
    }

    String fill(String sentence, StoredResult result, Period period) {
        return PLACE.matcher(sentence).replaceAll(place -> Matcher.quoteReplacement(value(place, result, period)));
    }

    private String value(MatchResult place, StoredResult result, Period period) {
        String name = place.group(1);
        return switch (name) {
            case "period" -> period.from().equals(period.to()) ? day(period.from(), "EEEE d MMMM") : day(period.from(), "d MMMM") + " – " + day(period.to(), "d MMMM");
            case "unit" -> texts.getMessage(unitKey(business), null, business.amountUnit(), locale);
            default -> cell(name, result);
        };
    }

    private String cell(String name, StoredResult result) {
        int column = result.indexOf(name);
        if (column < 0) {
            throw new IllegalStateException("The result has no column " + name);
        }
        List<Object> first = result.rows().getFirst();
        return switch (first.get(column)) {
            case null -> NOTHING;
            case BigDecimal number -> number(number, result.columns().get(column));
            case Object text -> text.toString();
        };
    }

    private String number(BigDecimal number, ResultColumn column) {
        NumberFormat format = NumberFormat.getInstance(locale);
        format.setRoundingMode(RoundingMode.HALF_UP);
        boolean percent = column.kind() == ColumnKind.PERCENT;
        format.setMaximumFractionDigits(!percent && number.abs().compareTo(LARGE) >= 0 ? 0 : 1);
        String sign = column.name().endsWith("_change_pct") && number.signum() > 0 ? "+" : "";
        String text = sign + format.format(number) + (percent ? texts.getMessage("percent", null, locale) : "");
        return percent || number.signum() < 0 ? LEFT_TO_RIGHT.formatted(text) : text;
    }

    private String day(LocalDate day, String pattern) {
        return business.calendar().format(day, pattern, locale);
    }
}
