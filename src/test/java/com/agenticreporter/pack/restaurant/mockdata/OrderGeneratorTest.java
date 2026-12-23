package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Line;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Status;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.BURGER;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.CAESAR_SALAD;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.FRENCH_FRIES;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.LATTE;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.LEMONADE;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.MUSHROOM_SOUP;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.NORTH;
import static com.agenticreporter.pack.restaurant.mockdata.RestaurantTwoEvents.REZA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class OrderGeneratorTest {

    private static final OffsetDateTime UNTIL = OffsetDateTime.parse("2026-12-22T09:28:00+03:30");
    private static final LocalDate YEAR_START = LocalDate.of(2025, 12, 22), NOVEMBER = LocalDate.of(2026, 11, 1), DECEMBER = LocalDate.of(2026, 12, 1);
    private static final List<MockOrder> RESTAURANT_TWO = orders(MockBusinesses.restaurantTwo(), YEAR_START);

    @Test
    void makesTheSameOrdersEveryTime() {
        assertThat(orders(MockBusinesses.cafeOne(), DECEMBER)).isEqualTo(orders(MockBusinesses.cafeOne(), DECEMBER));
    }

    @Test
    void makesTheSameDayWhereverTheDataBegins() {
        assertThat(ordersFrom(DECEMBER, RESTAURANT_TWO)).usingRecursiveFieldByFieldElementComparatorIgnoringFields("id")
                .isEqualTo(orders(MockBusinesses.restaurantTwo(), DECEMBER));
    }

    @Test
    void makesAboutTwoHundredThousandOrdersAYear() {
        long orders = MockBusinesses.all().stream().mapToLong(business -> orders(business, YEAR_START).size()).sum();

        assertThat(orders).isBetween(180_000L, 230_000L);
    }

    @Test
    void endsAtTheChosenMoment() {
        for (MockBusiness business : MockBusinesses.all()) {
            assertThat(orders(business, DECEMBER)).allSatisfy(order -> {
                assertThat(order.lastChange()).isBefore(UNTIL.plusMinutes(5));
                assertThat(order.payment() != null).isEqualTo(order.status() == Status.CLOSED);
            });
        }
    }

    @Test
    void countsAnOrderAfterMidnightForTheEveningBefore() {
        List<MockOrder> night = orders(MockBusinesses.nightGrill(), DECEMBER).stream()
                .filter(order -> order.openedAt().toLocalTime().isBefore(LocalTime.of(4, 0))).toList();

        assertThat(night).isNotEmpty().allSatisfy(order -> assertThat(order.businessDate()).isEqualTo(order.openedAt().toLocalDate().minusDays(1)));
    }

    @Test
    void takesNoOrdersInNorthOnFiveEvenings() {
        Predicate<MockOrder> eveningInNorth = order -> order.branchId() == NORTH && order.openedAt().getHour() >= 18;

        assertThat(between(16, 20)).noneMatch(eveningInNorth);
        assertThat(between(9, 13)).anyMatch(eveningInNorth);
    }

    @Test
    void sellsNoCaesarSaladOnFourDaysAndNoSoupSinceNovember() {
        assertThat(between(17, 20)).noneMatch(order -> contains(order, CAESAR_SALAD));
        assertThat(between(12, 16)).anyMatch(order -> contains(order, CAESAR_SALAD));
        assertThat(ordersFrom(LocalDate.of(2026, 11, 11), RESTAURANT_TWO)).noneMatch(order -> contains(order, MUSHROOM_SOUP));
    }

    @Test
    void raisesTheLattePriceInNovember() {
        assertThat(prices(LATTE, RESTAURANT_TWO.stream().filter(order -> order.businessDate().isBefore(NOVEMBER)).toList())).containsOnly(new BigDecimal("150"));
        assertThat(prices(LATTE, ordersFrom(NOVEMBER, RESTAURANT_TWO))).containsOnly(new BigDecimal("180"));
    }

    @Test
    void sellsColdDrinksWithADiscountInTheFirstWeekOfDecember() {
        assertThat(lines(LEMONADE, between(1, 7))).allSatisfy(line ->
                assertThat(line.discount()).isEqualByComparingTo(line.gross().multiply(new BigDecimal("0.20"))));
        assertThat(lines(LEMONADE, between(1, 7)).size()).isGreaterThan(lines(LEMONADE, between(8, 14)).size() * 5 / 4);
    }

    @Test
    void cancelsManyOrdersOfRezaSinceNovember() {
        List<MockOrder> sinceNovember = ordersFrom(NOVEMBER, RESTAURANT_TWO);

        assertThat(share(sinceNovember, order -> order.employeeId() == REZA, order -> order.status() == Status.CANCELLED)).isCloseTo(0.11, within(0.03));
        assertThat(share(sinceNovember, order -> order.employeeId() != REZA, order -> order.status() == Status.CANCELLED)).isCloseTo(0.02, within(0.01));
    }

    @Test
    void addsFriesToMostBurgersAndDeliversMoreAndMore() {
        assertThat(share(RESTAURANT_TWO, order -> contains(order, BURGER), order -> contains(order, FRENCH_FRIES))).isBetween(0.58, 0.72);
        assertThat(share(RESTAURANT_TWO, order -> order.businessDate().isBefore(YEAR_START.plusDays(30)), order -> order.channel().equals("DELIVERY"))).isCloseTo(0.21, within(0.03));
        assertThat(share(ordersFrom(DECEMBER, RESTAURANT_TWO), order -> true, order -> order.channel().equals("DELIVERY"))).isCloseTo(0.35, within(0.03));
    }

    private static List<MockOrder> orders(MockBusiness business, LocalDate from) {
        List<MockOrder> orders = new ArrayList<>();
        new OrderGenerator(business, UNTIL, 20261222).generate(from, orders::add);
        return orders;
    }

    private static List<MockOrder> ordersFrom(LocalDate day, List<MockOrder> orders) {
        return orders.stream().filter(order -> !order.businessDate().isBefore(day)).toList();
    }

    private static List<MockOrder> between(int firstOfDecember, int lastOfDecember) {
        return ordersFrom(DECEMBER.withDayOfMonth(firstOfDecember), RESTAURANT_TWO).stream()
                .filter(order -> !order.businessDate().isAfter(DECEMBER.withDayOfMonth(lastOfDecember))).toList();
    }

    private static boolean contains(MockOrder order, long productId) {
        return order.lines().stream().anyMatch(line -> line.productId() == productId);
    }

    private static List<Line> lines(long productId, List<MockOrder> orders) {
        return orders.stream().flatMap(order -> order.lines().stream()).filter(line -> line.productId() == productId).toList();
    }

    private static List<BigDecimal> prices(long productId, List<MockOrder> orders) {
        return lines(productId, orders).stream().map(Line::unitPrice).distinct().toList();
    }

    private static double share(List<MockOrder> orders, Predicate<MockOrder> all, Predicate<MockOrder> part) {
        return orders.stream().filter(all).filter(part).count() / (double) orders.stream().filter(all).count();
    }
}
