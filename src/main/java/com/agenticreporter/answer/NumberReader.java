package com.agenticreporter.answer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the numbers in a text, in Persian, Arabic or Latin digits. Dates, years and times are no numbers here. */
final class NumberReader {

    /**
     * @param text   the number as it is written, in Latin digits and without separators
     * @param after  the text behind it: a unit, the word million or a percent sign
     * @param around the number with a few words around it, for a message to the model
     */
    record Found(BigDecimal value, String text, String after, String around) {

        int decimals() {
            int point = text.indexOf('.');
            return point < 0 ? 0 : text.length() - point - 1;
        }
    }

    private static final String MONTHS = "ژانویه|فوریه|مارس|آوریل|مه|ژوئن|ژوئیه|جولای|اوت|آگوست|سپتامبر|اکتبر|نوامبر|دسامبر"
            + "|فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند"
            + "|january|february|march|april|may|june|july|august|september|october|november|december"
            + "|jan|feb|mar|apr|jun|jul|aug|sept?|oct|nov|dec"
            + "|farvardin|ordibehesht|khordad|tir|mordad|shahrivar|mehr|aban|azar|dey|bahman|esfand";
    private static final String YEAR = "(?:13|14|20)\\d\\d";
    private static final String DAY = "\\d{1,2}(?:st|nd|rd|th)?";
    private static final Pattern DATES = Pattern.compile("(?iu)" + String.join("|",
            "\\{\\{\\w+:\\w+}}",                                                                        // {{table:r1}}
            "\\d{4}[-/]\\d{1,2}(?:[-/]\\d{1,2})?",                                                       // 2026-12-21
            DAY + "(?:\\s*(?:تا|و|–|-|to|and|until)\\s*(?:(?:the|\\p{IsArabic}+)\\s+)?" + DAY + ")?\\s*(?:of\\s+)?(?:" + MONTHS + ")(?!\\p{L})(?:\\s*ماه)?(?:,?\\s*" + YEAR + ")?",
            "(?<!\\p{L})(?:" + MONTHS + ")\\s+" + YEAR,                                                  // December 2026
            "(?<!\\p{L})(?:" + MONTHS + ")\\s+" + DAY + "(?:\\s*(?:–|-|to|and|until)\\s*" + DAY + ")?(?![\\d.%]|,\\d)(?:,?\\s*" + YEAR + ")?",    // December 21
            "\\b\\d{1,2}:\\d\\d\\b",                                                                     // 09:28
            "ساعت(?:‌های|‌ها)?\\s*\\d{1,2}(?::\\d\\d)?(?:\\s*(?:تا|و)\\s*\\d{1,2}(?::\\d\\d)?)?",               // hour 18 to 22
            "\\b\\d{1,2}\\s*(?:am|pm|o'clock)\\b",
            "روز\\s*\\d{1,2}(?!\\s*(?:%|درصد|هزار|سفارش))",
            "(?<![\\d,.])" + YEAR + "(?![\\d,.])(?=\\s*(?:،|,|\\)|$|از|تا|\\())"));                       // a year alone
    private static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}\\p{N}_.])\\d[\\d,]*(?:\\.\\d+)?");

    private NumberReader() {
    }

    static List<Found> numbersOf(String text) {
        String latin = withLatinDigits(text);
        String withoutDates = blank(latin, DATES);
        List<Found> found = new ArrayList<>();
        Matcher number = NUMBER.matcher(withoutDates);
        while (number.find()) {
            String digits = number.group().replace(",", "");
            String after = withoutDates.substring(number.end(), Math.min(withoutDates.length(), number.end() + 24)).replace("*", "");
            String around = latin.substring(Math.max(0, number.start() - 30), Math.min(latin.length(), number.end() + 20)).replaceAll("\\s+", " ").strip();
            found.add(new Found(new BigDecimal(digits), digits, after, around));
        }
        return found;
    }

    /** Dates become spaces of the same length, so every position stays the same. */
    private static String blank(String text, Pattern pattern) {
        return pattern.matcher(text).replaceAll(match -> " ".repeat(match.end() - match.start()));
    }

    private static String withLatinDigits(String text) {
        StringBuilder latin = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            latin.append(switch (c) {
                case '٫' -> '.';
                case '٬' -> ',';
                case '٪' -> '%';
                case '−' -> '-';
                default -> c >= '۰' && c <= '۹' ? (char) ('0' + c - '۰') : c >= '٠' && c <= '٩' ? (char) ('0' + c - '٠') : c;
            });
        }
        return latin.toString();
    }
}
