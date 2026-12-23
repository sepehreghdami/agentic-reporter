package com.agenticreporter.pack.restaurant.report;

import com.agenticreporter.reports.Dimension;
import com.agenticreporter.reports.Filter;

/** Groups and filters that several reports share. */
final class Fields {

    static final int MAX_DAYS = 800;

    static final Dimension BY_BRANCH = Dimension.text("branch");
    static final Dimension BY_CHANNEL = Dimension.text("channel");
    static final Dimension BY_EMPLOYEE = Dimension.text("employee");
    static final Dimension BY_PRODUCT = Dimension.text("product");
    static final Dimension BY_CATEGORY = Dimension.text("category");

    static final Filter BRANCH = Filter.byName("branch");
    static final Filter CHANNEL = Filter.oneOf("channel", Channel.words());
    static final Filter EMPLOYEE = Filter.byName("employee");
    static final Filter PRODUCT = Filter.byName("product");
    static final Filter CATEGORY = Filter.byName("category");

    private Fields() {
    }
}
