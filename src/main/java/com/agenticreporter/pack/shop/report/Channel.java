package com.agenticreporter.pack.shop.report;

import java.util.Arrays;
import java.util.List;

/** How an order came in. */
enum Channel {
    WEB, APP, IN_STORE;

    static List<String> words() {
        return Arrays.stream(values()).map(Enum::name).toList();
    }
}
