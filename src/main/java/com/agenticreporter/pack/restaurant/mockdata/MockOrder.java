package com.agenticreporter.pack.restaurant.mockdata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * One generated order with everything that belongs to it.
 *
 * @param closedAt   only for a closed order
 * @param customerId may be empty
 * @param payment    only for a closed order
 * @param refund     only for a few closed orders
 */
record MockOrder(long id, long branchId, LocalDate businessDate, OffsetDateTime openedAt, OffsetDateTime closedAt, String channel, Status status,
                 long employeeId, Long customerId, int guests, List<Line> lines, BigDecimal tax, BigDecimal tip, Payment payment, Refund refund) {

    enum Status {OPEN, CLOSED, CANCELLED}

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
        return closedAt == null ? openedAt.plusMinutes(5) : closedAt;
    }
}
