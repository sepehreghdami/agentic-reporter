package com.agenticreporter.answer;

import java.lang.Character.UnicodeScript;

/**
 * Notices an answer in another script than the question, such as a Persian answer to an English question. Small models
 * do this when all names in the data are Persian. The check cannot tell languages with the same letters apart.
 */
public final class LanguageCheck {

    private static final int FEWEST_LETTERS = 8;                    // "OK" or "SQL?" says nothing about the language
    private static final double SMALLEST_SHARE = 0.2;               // an answer can consist mostly of names from the data, in the other script

    private LanguageCheck() {
    }

    public static boolean isInTheScriptOf(String question, String answer) {
        UnicodeScript script = shareOf(UnicodeScript.LATIN, question) >= 0.5 ? UnicodeScript.LATIN : UnicodeScript.ARABIC;
        return letters(question) < FEWEST_LETTERS || letters(answer) < FEWEST_LETTERS
                || shareOf(script, question) < 0.5 || shareOf(script, answer) >= SMALLEST_SHARE;
    }

    private static double shareOf(UnicodeScript script, String text) {
        return (double) text.codePoints().filter(Character::isLetter).filter(letter -> UnicodeScript.of(letter) == script).count() / Math.max(1, letters(text));
    }

    private static long letters(String text) {
        return text.codePoints().filter(Character::isLetter).count();
    }
}
