package com.agenticreporter.pack.shop.report;

import java.time.LocalDate;

/** @param status COMPLETED, the default, or CANCELLED */
public record OrdersQuery(LocalDate from, LocalDate to, String status, String branch, String channel, String employee) {
}
