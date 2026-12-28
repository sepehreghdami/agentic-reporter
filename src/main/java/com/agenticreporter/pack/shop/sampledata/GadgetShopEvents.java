package com.agenticreporter.pack.shop.sampledata;

import com.agenticreporter.pack.shop.sampledata.SampleShop.Branch;
import com.agenticreporter.pack.shop.sampledata.SampleShop.Employee;
import com.agenticreporter.pack.shop.sampledata.SampleShop.Product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.OptionalLong;
import java.util.Set;

/** The events that are planted in the Gadget Shop. So the right answer to a "why" question is known (docs/ARCHITECTURE.md, "Sample data"). */
final class GadgetShopEvents implements DayEvents {

    static final long NORTH = 4;
    static final long TOM = 72;
    static final long MOUSE = 10, PHONE_CASE = 20, SCREEN_PROTECTOR = 21, CHARGING_CABLE = 22, HEADPHONES = 30, MEMORY_CARD = 40, ACTION_CAMERA = 50, TRAVEL_ADAPTER = 70;

    private static final Set<Long> PHONE_ACCESSORIES = Set.of(PHONE_CASE, SCREEN_PROTECTOR, CHARGING_CABLE);
    private static final LocalDate NEW_MONTH = LocalDate.of(2026, 11, 1);
    private static final LocalDate LAST_ADAPTER = LocalDate.of(2026, 11, 10);
    private static final BigDecimal OLD_MOUSE_PRICE = new BigDecimal("25.00");
    private static final BigDecimal PHONE_ACCESSORIES_DISCOUNT = new BigDecimal("0.20");

    @Override
    public double demand(Product product, LocalDate day) {
        if (product.id() == MOUSE && !day.isBefore(NEW_MONTH)) {
            return 0.80;                                                            // dearer, so it sells less
        }
        if (product.id() == TRAVEL_ADAPTER && day.isAfter(LAST_ADAPTER)) {
            return 0;                                                               // still listed as active, but nobody can buy it
        }
        if (product.id() == HEADPHONES && isBetween(day, 17, 20)) {
            return 0;                                                               // out of stock for four days
        }
        return hasPhoneAccessoriesDiscount(product, day) ? 1.7 : 1;
    }

    @Override
    public BigDecimal price(Product product, LocalDate day) {
        return product.id() == MOUSE && day.isBefore(NEW_MONTH) ? OLD_MOUSE_PRICE : product.price();
    }

    @Override
    public BigDecimal discount(Product product, LocalDate day) {
        return hasPhoneAccessoriesDiscount(product, day) ? PHONE_ACCESSORIES_DISCOUNT : BigDecimal.ZERO;
    }

    @Override
    public boolean takesOrders(Branch branch, LocalDate day, int hour) {
        return !(branch.id() == NORTH && hour >= 18 && isBetween(day, 16, 20));     // the checkout did not work in the evening
    }

    @Override
    public double cancellationRate(Employee employee, LocalDate day) {
        return employee.id() == TOM && !day.isBefore(NEW_MONTH) ? 0.11 : 0.02;
    }

    @Override
    public double appShare(Branch branch, double progress) {
        return 0.20 + 0.15 * progress;
    }

    @Override
    public OptionalLong oftenAddedTo(long productId) {
        return productId == ACTION_CAMERA ? OptionalLong.of(MEMORY_CARD) : OptionalLong.empty();
    }

    private static boolean hasPhoneAccessoriesDiscount(Product product, LocalDate day) {
        return PHONE_ACCESSORIES.contains(product.id()) && isBetween(day, 1, 7);
    }

    private static boolean isBetween(LocalDate day, int firstOfDecember, int lastOfDecember) {
        return !day.isBefore(LocalDate.of(2026, 12, firstOfDecember)) && !day.isAfter(LocalDate.of(2026, 12, lastOfDecember));
    }
}
