package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Branch;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Employee;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.OptionalLong;

/** What differs from an ordinary day. Without any override nothing special ever happens. */
interface DayEvents {

    DayEvents NONE = new DayEvents() {
    };

    /** 1 is the usual demand, 0 means that the product cannot be ordered. */
    default double demand(Product product, LocalDate day) {
        return 1;
    }

    default BigDecimal price(Product product, LocalDate day) {
        return product.price();
    }

    /** Part of the price that every guest saves on this day, such as 0.2. */
    default BigDecimal discount(Product product, LocalDate day) {
        return BigDecimal.ZERO;
    }

    default boolean takesOrders(Branch branch, LocalDate day, int hour) {
        return true;
    }

    default double cancellationRate(Employee employee, LocalDate day) {
        return 0.02;
    }

    /** @param progress 0 on the first day of the data, 1 on the last */
    default double deliveryShare(Branch branch, double progress) {
        return branch.channels().delivery();
    }

    /** A second product that is often added to an order with this one. */
    default OptionalLong oftenAddedTo(long productId) {
        return OptionalLong.empty();
    }
}
