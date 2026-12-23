package com.agenticreporter.reports;

import java.util.regex.Pattern;

/** What the values of a column are. The web page and the Excel file choose the format by it. */
public enum ColumnKind {
    TEXT, DATE, TIME, NUMBER, AMOUNT, PERCENT;

    private static final Pattern PERCENT_NAME = Pattern.compile("pct|perc|rate|share|ratio|margin_p|change_p|درصد|سهم", Pattern.CASE_INSENSITIVE);

    /** In a query of the model only the name of a column can tell that it holds percentages. */
    public static boolean isNameOfPercentage(String column) {
        return PERCENT_NAME.matcher(column).find();
    }
}
