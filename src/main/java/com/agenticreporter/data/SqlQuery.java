package com.agenticreporter.data;

import java.util.List;

/** A query that our own code has built: fixed SQL with a question mark for every value. */
public record SqlQuery(String text, List<Object> parameters) {

    public SqlQuery {
        parameters = List.copyOf(parameters);
    }
}
