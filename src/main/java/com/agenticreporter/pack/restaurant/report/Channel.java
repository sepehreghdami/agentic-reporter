package com.agenticreporter.pack.restaurant.report;

import java.util.Arrays;
import java.util.List;

/** How an order came in. */
enum Channel {
    DINE_IN, TAKEAWAY, DELIVERY;

    static List<String> words() {
        return Arrays.stream(values()).map(Enum::name).toList();
    }
}
