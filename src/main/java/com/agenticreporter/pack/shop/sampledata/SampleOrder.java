package com.agenticreporter.pack.shop.sampledata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * One generated order with everything that belongs to it.
 *
 * @param completedAt only for a completed order
 * @param customerId  empty for a purchase without an account
 * @param payment     only for a completed order
 * @param refund      only for a few completed orders
 */
record SampleOrder(long id, long branchId, LocalDate businessDate, OffsetDateTime placedAt, OffsetDateTime completedAt, String channel, Status status,
                 long employeeId, Long customerId, List<Line> lines, BigDecimal tax, BigDecimal shipping, Payment payment, Refund refund) {

    enum Status {OPEN, COMPLETED, CANCELLED}

    record Line(long productId, int quantity, BigDecimal unitPrice, BigDecimal unitCost, BigDecimal discount) {

        BigDecimal gross() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }

        BigDecimal net() {
            return gross().subtract(discount);
        }
    }

    record Payment(String method, BigDecimal amount) {
    }

    record Refund(LocalDate businessDate, OffsetDateTime at, String method, BigDecimal amount, String reason) {
    }

    BigDecimal subtotal() {
        return lines.stream().map(Line::gross).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal discount() {
        return lines.stream().map(Line::discount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal net() {
        return subtotal().subtract(discount());
    }

    OffsetDateTime lastChange() {
        return completedAt == null ? placedAt.plusMinutes(5) : completedAt;
    }
}
