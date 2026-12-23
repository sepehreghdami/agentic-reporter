package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Branch;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Employee;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.OptionalLong;
import java.util.Set;

/** The events that are planted in Restaurant Two (DESIGN.md, section 16.4). So the right answer to a "why" question is known. */
final class RestaurantTwoEvents implements DayEvents {

    static final long NORTH = 4;
    static final long REZA = 72;
    static final long LATTE = 10, ICED_LATTE = 20, LEMONADE = 21, MOJITO = 22, CAESAR_SALAD = 30, FRENCH_FRIES = 40, BURGER = 50, MUSHROOM_SOUP = 70;

    private static final Set<Long> COLD_DRINKS = Set.of(ICED_LATTE, LEMONADE, MOJITO);
    private static final LocalDate NEW_MONTH = LocalDate.of(2026, 11, 1);
    private static final LocalDate LAST_SOUP = LocalDate.of(2026, 11, 10);
    private static final BigDecimal OLD_LATTE_PRICE = new BigDecimal("150");
    private static final BigDecimal COLD_DRINKS_DISCOUNT = new BigDecimal("0.20");

    @Override
    public double demand(Product product, LocalDate day) {
        if (product.id() == LATTE && !day.isBefore(NEW_MONTH)) {
            return 0.80;                                                            // dearer, so it sells less
        }
        if (product.id() == MUSHROOM_SOUP && day.isAfter(LAST_SOUP)) {
            return 0;                                                               // forgotten on the menu
        }
        if (product.id() == CAESAR_SALAD && isBetween(day, 17, 20)) {
            return 0;                                                               // sold out for four days
        }
        return hasColdDrinksDiscount(product, day) ? 1.7 : 1;
    }

    @Override
    public BigDecimal price(Product product, LocalDate day) {
        return product.id() == LATTE && day.isBefore(NEW_MONTH) ? OLD_LATTE_PRICE : product.price();
    }

    @Override
    public BigDecimal discount(Product product, LocalDate day) {
        return hasColdDrinksDiscount(product, day) ? COLD_DRINKS_DISCOUNT : BigDecimal.ZERO;
    }

    @Override
    public boolean takesOrders(Branch branch, LocalDate day, int hour) {
        return !(branch.id() == NORTH && hour >= 18 && isBetween(day, 16, 20));     // the kitchen was closed in the evening
    }

    @Override
    public double cancellationRate(Employee employee, LocalDate day) {
        return employee.id() == REZA && !day.isBefore(NEW_MONTH) ? 0.11 : 0.02;
    }

    @Override
    public double deliveryShare(Branch branch, double progress) {
        return 0.20 + 0.15 * progress;
    }

    @Override
    public OptionalLong oftenAddedTo(long productId) {
        return productId == BURGER ? OptionalLong.of(FRENCH_FRIES) : OptionalLong.empty();
    }

    private static boolean hasColdDrinksDiscount(Product product, LocalDate day) {
        return COLD_DRINKS.contains(product.id()) && isBetween(day, 1, 7);
    }

    private static boolean isBetween(LocalDate day, int firstOfDecember, int lastOfDecember) {
        return !day.isBefore(LocalDate.of(2026, 12, firstOfDecember)) && !day.isAfter(LocalDate.of(2026, 12, lastOfDecember));
    }
}
