package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.reports.GroupedReport;
import com.agenticreporter.reports.GroupedReportRequest;
import com.agenticreporter.reports.Periods;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * What a caller may ask of the five reports with figures. The same record serves the REST endpoint and the tool of the
 * assistant. Only the two dates are needed. A filter that a report does not have gives an error.
 */
public record FiguresQuery(LocalDate from, LocalDate to, LocalDate compareFrom, LocalDate compareTo, String groupBy,
                           String branch, String channel, String employee, String product, String category,
                           String orderBy, String direction, Integer limit) {

    GroupedReportRequest toRequest(GroupedReport report, String defaultGroup) {
        Map<String, String> filters = new HashMap<>();
        filters.put("branch", branch);
        filters.put("channel", channel);
        filters.put("employee", employee);
        filters.put("product", product);
        filters.put("category", category);
        String group = groupBy == null || groupBy.isBlank() ? defaultGroup : groupBy;
        return new GroupedReportRequest(Periods.checked(from, to, compareFrom, compareTo, report.maxDays()), group, filters, orderBy, direction, limit);
    }
}
