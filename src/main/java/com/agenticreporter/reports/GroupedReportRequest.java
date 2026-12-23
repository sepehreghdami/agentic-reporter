package com.agenticreporter.reports;

import java.util.Map;

/**
 * What a caller wants from a grouped report. The words are not checked yet.
 *
 * @param groupBy   may be empty: then the result has one row
 * @param filters   from the column to the wanted value. Empty values are left out
 * @param orderBy   any column of the result
 * @param direction asc or desc
 */
public record GroupedReportRequest(Periods periods, String groupBy, Map<String, String> filters, String orderBy, String direction, Integer limit) {
}
