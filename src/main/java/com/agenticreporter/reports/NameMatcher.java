package com.agenticreporter.reports;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Compares names the way people type them: Arabic or Persian letters, with or without half-spaces, with small mistakes. */
public final class NameMatcher {

    private static final int MAX_SUGGESTIONS = 5;

    private NameMatcher() {
    }

    /** One spelling for all ways to write the same name. */
    public static String normalize(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFKC)
                .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('ة', 'ه').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replaceAll("[\\p{Mn}\\u0640]", "")                             // vowel signs and the stretched line between letters
                .replaceAll("[\\p{Cf}\\s_\\-]+", " ")                            // the half-space becomes a space
                .strip().toLowerCase(Locale.ROOT);
    }

    public static boolean same(String one, String other) {
        return normalize(one).equals(normalize(other));
    }

    /** The names that look most like the input, the best first. Empty if none is close. */
    public static List<String> close(String input, Collection<String> names) {
        String wanted = normalize(input).replace(" ", "");
        return names.stream().distinct()
                .filter(name -> distance(wanted, name) <= Math.max(1, wanted.length() / 3))
                .sorted(Comparator.comparingInt((String name) -> distance(wanted, name)).thenComparing(Comparator.naturalOrder()))
                .limit(MAX_SUGGESTIONS).toList();
    }

    /** 0 if one text contains the other, otherwise the number of letters to change. */
    private static int distance(String wanted, String name) {
        String candidate = normalize(name).replace(" ", "");
        if (wanted.length() >= 2 && candidate.contains(wanted) || candidate.length() >= 2 && wanted.contains(candidate)) {
            return 0;
        }
        int[] previous = new int[candidate.length() + 1];
        for (int j = 0; j <= candidate.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= wanted.length(); i++) {
            int[] current = new int[candidate.length() + 1];
            current[0] = i;
            for (int j = 1; j <= candidate.length(); j++) {
                int replaced = previous[j - 1] + (wanted.charAt(i - 1) == candidate.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(replaced, 1 + Math.min(previous[j], current[j - 1]));
            }
            previous = current;
        }
        return previous[candidate.length()];
    }
}
