package com.agenticreporter.reports;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** Reads an input that must be one of a few words. A wrong word gives an error that lists the right ones. */
public final class Choice {

    private Choice() {
    }

    /** @return null if there is no input */
    public static <E extends Enum<E>> E of(Class<E> type, String parameter, String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        for (E value : type.getEnumConstants()) {
            if (value.name().equalsIgnoreCase(input.strip())) {
                return value;
            }
        }
        throw invalid(parameter, Arrays.stream(type.getEnumConstants()).map(Enum::name).toList());
    }

    /** @return the word as it stands in the list, or null if there is no input */
    public static String of(Collection<String> allowed, String parameter, String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        return allowed.stream().filter(word -> word.equalsIgnoreCase(input.strip())).findFirst()
                .orElseThrow(() -> invalid(parameter, List.copyOf(allowed)));
    }

    private static ReportException invalid(String parameter, List<String> allowed) {
        return new ReportException(ReportError.INVALID_INPUT, parameter + " is one of " + String.join(", ", allowed));
    }
}
