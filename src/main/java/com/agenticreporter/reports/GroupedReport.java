package com.agenticreporter.reports;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The definition of a report that adds up the rows of one view: which figures, which groups, which filters.
 *
 * @param measures the first one decides the order of the groups if the caller does not
 * @param count    the figure that says how many rows were found
 */
public record GroupedReport(String view, int maxDays, List<Measure> measures, String count, Map<String, Dimension> dimensions, Map<String, Filter> filters) {

    public static GroupedReport of(String view, int maxDays, List<Measure> measures, String count, List<Dimension> dimensions, List<Filter> filters) {
        return new GroupedReport(view, maxDays, List.copyOf(measures), count, byName(dimensions, Dimension::name), byName(filters, Filter::column));
    }

    private static <T> Map<String, T> byName(List<T> parts, Function<T, String> name) {
        return parts.stream().collect(Collectors.toMap(name, part -> part, (a, b) -> a, LinkedHashMap::new));
    }
}
