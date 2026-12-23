package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.calendar.CalendarSystem;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.List;

/** One business of the mock data: its master data, and how an ordinary day looks. */
record MockBusiness(long id, String name, String amountUnit, ZoneId timeZone, String locale, CalendarSystem calendar, DayOfWeek weekStart,
                    boolean wholeTips, List<Branch> branches, List<Category> categories, List<User> users, List<String> customers,
                    List<String> refundReasons, DayEvents events) {

    /**
     * @param ordersPerDay average number of orders on the last days of the data
     * @param openingHour  first hour with orders; an hour from 24 on lies after midnight and belongs to the evening before
     * @param hourWeights  how busy each hour is, beginning with the opening hour
     * @param weekWeights  how busy each day is, beginning with Monday
     */
    record Branch(long id, String name, String kind, double ordersPerDay, int openingHour, double[] hourWeights, double[] weekWeights,
                  Channels channels, List<Employee> staff) {
    }

    /** Shares of the three channels; the rest is DINE_IN. */
    record Channels(double delivery, double takeaway) {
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

    List<Product> products() {
        return categories.stream().flatMap(category -> category.products().stream()).toList();
    }
}
