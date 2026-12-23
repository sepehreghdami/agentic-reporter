package com.agenticreporter.data;

import java.util.List;

/**
 * The rows of one query.
 *
 * @param complete false if there were more rows than the limit allows
 */
public record QueryRows(List<String> columns, List<List<Object>> rows, boolean complete) {
}
