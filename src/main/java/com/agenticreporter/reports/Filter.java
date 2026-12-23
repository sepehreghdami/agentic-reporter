package com.agenticreporter.reports;

import java.util.List;

/**
 * A filter compares one column of the view with one value.
 *
 * @param allowed the possible values, or empty if they are names: then the {@link NameDirectory} knows them
 */
public record Filter(String column, List<String> allowed) {

    public static Filter byName(String column) {
        return new Filter(column, List.of());
    }

    public static Filter oneOf(String column, List<String> values) {
        return new Filter(column, List.copyOf(values));
    }

    boolean isName() {
        return allowed.isEmpty();
    }
}
