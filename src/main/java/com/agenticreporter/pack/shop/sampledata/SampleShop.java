package com.agenticreporter.pack.shop.sampledata;

import com.agenticreporter.calendar.CalendarSystem;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** One shop of the sample data: its master data, and how an ordinary day looks. */
record SampleShop(long id, String name, String amountUnit, ZoneId timeZone, String locale, CalendarSystem calendar, DayOfWeek weekStart,
                  BigDecimal shippingFee, BigDecimal freeShippingFrom, List<Branch> branches, List<Category> categories, List<User> users,
                  List<String> cities, List<String> refundReasons, DayEvents events) {

    /** From the first day of 2024 to 21 December 2026, the last complete day of the sample data. */
    private static final int DAYS_WITH_NEW_CUSTOMERS = 1_086;

    /**
     * @param ordersPerDay average number of orders on the last days of the data
     * @param openingHour  first hour with orders; an hour from 24 on lies after midnight and belongs to the day before
     * @param hourWeights  how busy each hour is, beginning with the opening hour
     * @param weekWeights  how busy each day is, beginning with Monday
     */
    record Branch(long id, String name, String kind, double ordersPerDay, int openingHour, double[] hourWeights, double[] weekWeights,
                  Channels channels, List<Employee> staff) {

        private static final LocalDate FIRST_CUSTOMER = LocalDate.of(2024, 1, 1);
        private static final int CUSTOMERS_PER_DAILY_ORDER = 20;
        private static final long CUSTOMER_IDS_PER_BRANCH = 10_000;

        int customers() {
            return (int) (ordersPerDay * CUSTOMERS_PER_DAILY_ORDER);
        }

        long firstCustomerId() {
            return id * CUSTOMER_IDS_PER_BRANCH + 1;
        }

        /** The customers registered one after the other, evenly spread over the time. */
        LocalDate registeredOn(int customer) {
            return FIRST_CUSTOMER.plusDays((long) customer * DAYS_WITH_NEW_CUSTOMERS / customers());
        }

        int customersUntil(LocalDate day) {
            long days = Math.clamp(ChronoUnit.DAYS.between(FIRST_CUSTOMER, day) + 1, 0, DAYS_WITH_NEW_CUSTOMERS);
            return (int) (days * customers() / DAYS_WITH_NEW_CUSTOMERS);
        }
    }

    /** Shares of the three channels; the rest is IN_STORE. */
    record Channels(double app, double web) {
    }

    record Employee(long id, String name, String displayName) {

        static Employee named(long id, String name) {
            return new Employee(id, name, name);
        }
    }

    record Category(long id, String name, List<String> aliases, List<Product> products) {
    }

    /** @param weight how often the product is chosen, compared with the others */
    record Product(long id, String name, BigDecimal price, BigDecimal unitCost, double weight, List<String> aliases) {

        static Product of(long id, String name, String price, String unitCost, double weight, String... aliases) {
            return new Product(id, name, new BigDecimal(price), new BigDecimal(unitCost), weight, List.of(aliases));
        }
    }

    /** @param branchIds empty for an owner, who sees every branch */
    record User(long id, String login, String role, boolean seesCosts, List<Long> branchIds) {

        static User owner(long id, String login) {
            return new User(id, login, "OWNER", true, List.of());
        }

        static User manager(long id, String login, Long... branchIds) {
            return new User(id, login, "MANAGER", false, List.of(branchIds));
        }
    }

    /** Every second customer lives in the first city. */
    String cityOf(int customer) {
        return cities.get(customer % 2 == 0 ? 0 : customer % cities.size());
    }

    List<Product> products() {
        return categories.stream().flatMap(category -> category.products().stream()).toList();
    }
}
