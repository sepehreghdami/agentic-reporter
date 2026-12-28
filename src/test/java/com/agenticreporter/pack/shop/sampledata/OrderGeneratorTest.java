package com.agenticreporter.pack.shop.sampledata;

import com.agenticreporter.pack.shop.sampledata.SampleOrder.Line;
import com.agenticreporter.pack.shop.sampledata.SampleOrder.Status;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.ACTION_CAMERA;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.HEADPHONES;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.MEMORY_CARD;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.MOUSE;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.SCREEN_PROTECTOR;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.TRAVEL_ADAPTER;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.NORTH;
import static com.agenticreporter.pack.shop.sampledata.GadgetShopEvents.TOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class OrderGeneratorTest {

    private static final OffsetDateTime UNTIL = OffsetDateTime.parse("2026-12-22T11:28:00+01:00");
    private static final LocalDate YEAR_START = LocalDate.of(2025, 12, 22), NOVEMBER = LocalDate.of(2026, 11, 1), DECEMBER = LocalDate.of(2026, 12, 1);
    private static final List<SampleOrder> GADGET_SHOP = orders(SampleShops.gadgetShop(), YEAR_START);

    @Test
    void makesTheSameOrdersEveryTime() {
        assertThat(orders(SampleShops.bookshopOne(), DECEMBER)).isEqualTo(orders(SampleShops.bookshopOne(), DECEMBER));
    }

    @Test
    void makesTheSameDayWhereverTheDataBegins() {
        assertThat(ordersFrom(DECEMBER, GADGET_SHOP)).usingRecursiveFieldByFieldElementComparatorIgnoringFields("id")
                .isEqualTo(orders(SampleShops.gadgetShop(), DECEMBER));
    }

    @Test
    void makesAboutTwoHundredThousandOrdersAYear() {
        long orders = SampleShops.all().stream().mapToLong(business -> orders(business, YEAR_START).size()).sum();

        assertThat(orders).isBetween(180_000L, 230_000L);
    }

    @Test
    void endsAtTheChosenMoment() {
        for (SampleShop business : SampleShops.all()) {
            assertThat(orders(business, DECEMBER)).allSatisfy(order -> {
                assertThat(order.lastChange()).isBefore(UNTIL.plusMinutes(5));
                assertThat(order.payment() != null).isEqualTo(order.status() == Status.COMPLETED);
            });
        }
    }

    @Test
    void countsAnOrderAfterMidnightForTheDayBefore() {
        List<SampleOrder> night = orders(SampleShops.nightShop(), DECEMBER).stream()
                .filter(order -> order.placedAt().toLocalTime().isBefore(LocalTime.of(4, 0))).toList();

        assertThat(night).isNotEmpty().allSatisfy(order -> assertThat(order.businessDate()).isEqualTo(order.placedAt().toLocalDate().minusDays(1)));
    }

    @Test
    void takesNoOrdersInNorthOnFiveEvenings() {
        Predicate<SampleOrder> eveningInNorth = order -> order.branchId() == NORTH && order.placedAt().getHour() >= 18;

        assertThat(between(16, 20)).noneMatch(eveningInNorth);
        assertThat(between(9, 13)).anyMatch(eveningInNorth);
    }

    @Test
    void sellsNoHeadphonesOnFourDaysAndNoTravelAdapterSinceNovember() {
        assertThat(between(17, 20)).noneMatch(order -> contains(order, HEADPHONES));
        assertThat(between(12, 16)).anyMatch(order -> contains(order, HEADPHONES));
        assertThat(ordersFrom(LocalDate.of(2026, 11, 11), GADGET_SHOP)).noneMatch(order -> contains(order, TRAVEL_ADAPTER));
    }

    @Test
    void raisesThePriceOfTheMouseInNovember() {
        assertThat(prices(MOUSE, GADGET_SHOP.stream().filter(order -> order.businessDate().isBefore(NOVEMBER)).toList())).containsOnly(new BigDecimal("25.00"));
        assertThat(prices(MOUSE, ordersFrom(NOVEMBER, GADGET_SHOP))).containsOnly(new BigDecimal("30.00"));
    }

    @Test
    void sellsPhoneAccessoriesWithADiscountInTheFirstWeekOfDecember() {
        assertThat(lines(SCREEN_PROTECTOR, between(1, 7))).allSatisfy(line ->
                assertThat(line.discount()).isEqualByComparingTo(line.gross().multiply(new BigDecimal("0.20"))));
        assertThat(lines(SCREEN_PROTECTOR, between(1, 7)).size()).isGreaterThan(lines(SCREEN_PROTECTOR, between(8, 14)).size() * 5 / 4);
    }

    @Test
    void cancelsManyOrdersOfTomSinceNovember() {
        List<SampleOrder> sinceNovember = ordersFrom(NOVEMBER, GADGET_SHOP);

        assertThat(share(sinceNovember, order -> order.employeeId() == TOM, order -> order.status() == Status.CANCELLED)).isCloseTo(0.11, within(0.03));
        assertThat(share(sinceNovember, order -> order.employeeId() != TOM, order -> order.status() == Status.CANCELLED)).isCloseTo(0.02, within(0.01));
    }

    @Test
    void addsAMemoryCardToMostCamerasAndGetsMoreAndMoreOrdersFromTheApp() {
        assertThat(share(GADGET_SHOP, order -> contains(order, ACTION_CAMERA), order -> contains(order, MEMORY_CARD))).isBetween(0.58, 0.72);
        assertThat(share(GADGET_SHOP, order -> order.businessDate().isBefore(YEAR_START.plusDays(30)), order -> order.channel().equals("APP"))).isCloseTo(0.21, within(0.03));
        assertThat(share(ordersFrom(DECEMBER, GADGET_SHOP), order -> true, order -> order.channel().equals("APP"))).isCloseTo(0.35, within(0.03));
    }

    private static List<SampleOrder> orders(SampleShop business, LocalDate from) {
        List<SampleOrder> orders = new ArrayList<>();
        new OrderGenerator(business, UNTIL, 20261222).generate(from, orders::add);
        return orders;
    }

    private static List<SampleOrder> ordersFrom(LocalDate day, List<SampleOrder> orders) {
        return orders.stream().filter(order -> !order.businessDate().isBefore(day)).toList();
    }

    private static List<SampleOrder> between(int firstOfDecember, int lastOfDecember) {
        return ordersFrom(DECEMBER.withDayOfMonth(firstOfDecember), GADGET_SHOP).stream()
                .filter(order -> !order.businessDate().isAfter(DECEMBER.withDayOfMonth(lastOfDecember))).toList();
    }

    private static boolean contains(SampleOrder order, long productId) {
        return order.lines().stream().anyMatch(line -> line.productId() == productId);
    }

    private static List<Line> lines(long productId, List<SampleOrder> orders) {
        return orders.stream().flatMap(order -> order.lines().stream()).filter(line -> line.productId() == productId).toList();
    }

    private static List<BigDecimal> prices(long productId, List<SampleOrder> orders) {
        return lines(productId, orders).stream().map(Line::unitPrice).distinct().toList();
    }

    private static double share(List<SampleOrder> orders, Predicate<SampleOrder> all, Predicate<SampleOrder> part) {
        return orders.stream().filter(all).filter(part).count() / (double) orders.stream().filter(all).count();
    }
}
