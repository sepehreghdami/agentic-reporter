package com.agenticreporter.sql;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a query of the model may read. The package of the business type provides it.
 *
 * @param views       the columns of every view
 * @param costColumns columns that only users with the right to see costs may read
 * @param dateColumns columns that limit a query to a time
 * @param nameColumns columns that hold names which the {@code NameDirectory} knows
 */
public record ViewCatalog(Map<String, List<String>> views, Set<String> costColumns, Set<String> dateColumns, Set<String> nameColumns) {

    boolean showsCosts(String view) {
        return views.get(view).stream().anyMatch(costColumns::contains);
    }
}
