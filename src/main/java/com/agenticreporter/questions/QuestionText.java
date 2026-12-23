package com.agenticreporter.questions;

import com.agenticreporter.reports.NameMatcher;

import java.util.regex.Pattern;

/** One spelling for the same question: "How much did we sell yesterday ?" and "how much did we sell yesterday". */
final class QuestionText {

    /** A point or comma inside a number stays, because 1.5 is not 15. Signs such as &lt; or % stay as well. */
    private static final Pattern PUNCTUATION = Pattern.compile("(?<!\\d)[.,:]|[.,:](?!\\d)|[?؟!;؛،…'\"’‘“”«»]");

    private QuestionText() {
    }

    static String normalize(String text) {
        String words = PUNCTUATION.matcher(NameMatcher.normalize(text)).replaceAll(" ").replaceAll("\\s+", " ").strip();
        return words.chars().map(c -> Character.isDigit(c) ? '0' + Character.digit(c, 10) : c)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }
}
