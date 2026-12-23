package com.agenticreporter.pack.restaurant.report;

import java.time.LocalDate;

/** @param status CLOSED, the default, or CANCELLED */
public record OrdersQuery(LocalDate from, LocalDate to, String status, String branch, String channel, String employee) {
}
