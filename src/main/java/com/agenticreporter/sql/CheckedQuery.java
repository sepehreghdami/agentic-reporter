package com.agenticreporter.sql;

import java.util.List;

/**
 * A query of the model that the guard has accepted.
 *
 * @param sql           written out again from the parsed form. Comments and everything else that the parser did not understand are gone
 * @param hasDateFilter whether a condition on a date column exists
 * @param names         conditions such as product = 'Latte'
 * @param pattern       the query without its values: view | measures | groups | filters. Equal questions have equal patterns
 */
public record CheckedQuery(String sql, boolean hasDateFilter, List<NameCondition> names, String pattern) {

    public record NameCondition(String column, String value) {
    }
}
