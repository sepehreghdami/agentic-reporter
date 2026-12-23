package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Branch;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Employee;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Product;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Line;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Payment;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Refund;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

/**
 * Invents the orders of one business. Every branch and day has its own random numbers, made from the seed. So the same
 * settings always give the same orders, and the orders of a day do not depend on the day on which the data begins.
 */
final class OrderGenerator {

    /** Lower ids stay free for orders that somebody adds by hand. */
    private static final long FIRST_ORDER_ID = 10_000;
    /** The business grows a little during this time before the end of the data. */
    private static final int GROWTH_DAYS = 365;
    private static final double GROWTH = 0.12;

    private static final double[] PRODUCTS_PER_ORDER = {0.25, 0.40, 0.25, 0.10};        // 1, 2, 3 or 4 different products
    private static final double[] PIECES_PER_PRODUCT = {0.80, 0.17, 0.03};              // 1, 2 or 3 pieces
    private static final double SECOND_PRODUCT_RATE = 0.6;
    private static final double REGULAR_GUEST_RATE = 0.06;                              // they get 10% off everything
    private static final BigDecimal REGULAR_GUEST_DISCOUNT = new BigDecimal("0.10");
    private static final BigDecimal TAX = new BigDecimal("0.10");
    private static final double TIP_RATE = 0.30;
    private static final double REFUND_RATE = 0.005;

    private final MockBusiness business;
    private final OffsetDateTime until;
    private final long seed;
    private final LocalDate lastDay;

    OrderGenerator(MockBusiness business, OffsetDateTime until, long seed) {
        this.business = business;
        this.until = until;
        this.seed = seed;
        this.lastDay = until.atZoneSameInstant(business.timeZone()).toLocalDate();
    }

    /** Hands over the orders one by one, day by day. */
    void generate(LocalDate from, Consumer<MockOrder> target) {
        long nextId = FIRST_ORDER_ID;
        for (LocalDate day = from; !day.isAfter(lastDay); day = day.plusDays(1)) {
            for (Branch branch : business.branches()) {
                for (MockOrder order : ordersOf(branch, day, nextId)) {
                    target.accept(order);
                    nextId = order.id() + 1;
                }
            }
        }
    }

    private List<MockOrder> ordersOf(Branch branch, LocalDate day, long firstId) {
        RandomGenerator random = new SplittableRandom(seed * 1_000_003 + branch.id() * 100_003 + day.toEpochDay());
        double progress = Math.clamp(1 - ChronoUnit.DAYS.between(day, lastDay) / (double) GROWTH_DAYS, 0, 1);
        double mean = branch.ordersPerDay() * branch.weekWeights()[day.getDayOfWeek().getValue() - 1] * (1 - GROWTH * (1 - progress));
        long count = Math.max(0, Math.round(mean + Math.sqrt(mean) * random.nextGaussian()));

        List<OffsetDateTime> openings = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int hour = branch.openingHour() + pick(random, branch.hourWeights());
            OffsetDateTime openedAt = localTime(day, hour, random.nextInt(60), business.timeZone());
            if (business.events().takesOrders(branch, day, hour) && openedAt.isBefore(until)) {
                openings.add(openedAt);
            }
        }
        openings.sort(null);

        List<MockOrder> orders = new ArrayList<>(openings.size());
        for (OffsetDateTime openedAt : openings) {
            orders.add(order(random, firstId + orders.size(), branch, day, openedAt, progress));
        }
        return orders;
    }

    private MockOrder order(RandomGenerator random, long id, Branch branch, LocalDate day, OffsetDateTime openedAt, double progress) {
        String channel = channel(random, branch, progress);
        boolean atTable = channel.equals("DINE_IN");
        Employee employee = branch.staff().get(random.nextInt(branch.staff().size()));
        boolean cancelled = random.nextDouble() < business.events().cancellationRate(employee, day);
        OffsetDateTime closedAt = openedAt.plusMinutes(minutesOpen(random, channel));
        Status status = cancelled ? Status.CANCELLED : closedAt.isBefore(until) ? Status.CLOSED : Status.OPEN;
        boolean knownCustomer = random.nextDouble() < (channel.equals("DELIVERY") ? 0.8 : 0.1);
        Long customerId = knownCustomer ? 1L + random.nextInt(business.customers().size()) : null;

        List<Line> lines = lines(random, day);
        BigDecimal net = lines.stream().map(Line::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tax = net.multiply(TAX).setScale(2, RoundingMode.HALF_UP);
        BigDecimal tip = atTable && random.nextDouble() < TIP_RATE ? tip(random, net) : BigDecimal.ZERO;
        int guests = atTable ? 1 + random.nextInt(6) : 0;

        Payment payment = null;
        Refund refund = null;
        if (status == Status.CLOSED) {
            payment = new Payment(paymentMethod(random, channel), net.add(tax).add(tip));
            refund = refund(random, day, payment.method(), net);
        }
        return new MockOrder(id, branch.id(), day, openedAt, status == Status.CLOSED ? closedAt : null, channel, status, employee.id(), customerId, guests,
                lines, tax, tip, payment, refund);
    }

    private List<Line> lines(RandomGenerator random, LocalDate day) {
        DayEvents events = business.events();
        List<Product> menu = business.products();
        double[] weights = menu.stream().mapToDouble(product -> product.weight() * events.demand(product, day)).toArray();
        int wanted = 1 + pick(random, PRODUCTS_PER_ORDER);
        Set<Product> chosen = new LinkedHashSet<>();
        while (chosen.size() < wanted) {
            chosen.add(menu.get(pick(random, weights)));
        }
        for (Product product : List.copyOf(chosen)) {
            OptionalLong second = events.oftenAddedTo(product.id());
            if (second.isPresent() && random.nextDouble() < SECOND_PRODUCT_RATE) {
                menu.stream().filter(other -> other.id() == second.getAsLong()).forEach(chosen::add);
            }
        }

        BigDecimal guestDiscount = random.nextDouble() < REGULAR_GUEST_RATE ? REGULAR_GUEST_DISCOUNT : BigDecimal.ZERO;
        List<Line> lines = new ArrayList<>(chosen.size());
        for (Product product : chosen) {
            int quantity = 1 + pick(random, PIECES_PER_PRODUCT);
            BigDecimal price = events.price(product, day);
            BigDecimal rate = events.discount(product, day).max(guestDiscount);
            BigDecimal discount = price.multiply(BigDecimal.valueOf(quantity)).multiply(rate).setScale(2, RoundingMode.HALF_UP);
            lines.add(new Line(product.id(), quantity, price, product.unitCost(), discount));
        }
        return lines;
    }

    private String channel(RandomGenerator random, Branch branch, double progress) {
        double delivery = business.events().deliveryShare(branch, progress);
        double value = random.nextDouble();
        if (value < delivery) {
            return "DELIVERY";
        }
        return value < delivery + branch.channels().takeaway() ? "TAKEAWAY" : "DINE_IN";
    }

    private static long minutesOpen(RandomGenerator random, String channel) {
        double minutes = switch (channel) {
            case "DINE_IN" -> 55 + 13 * random.nextGaussian();
            case "DELIVERY" -> 38 + 8 * random.nextGaussian();
            default -> 15 + 4 * random.nextGaussian();
        };
        return Math.max(5, Math.round(minutes));
    }

    private BigDecimal tip(RandomGenerator random, BigDecimal net) {
        BigDecimal tip = net.multiply(BigDecimal.valueOf(0.05 + 0.05 * random.nextDouble()));
        return tip.setScale(business.wholeTips() ? 0 : 1, RoundingMode.HALF_UP);
    }

    private static String paymentMethod(RandomGenerator random, String channel) {
        if (channel.equals("DELIVERY") && random.nextDouble() < 0.7) {
            return "ONLINE";
        }
        return random.nextDouble() < 0.86 ? "CARD" : "CASH";
    }

    private Refund refund(RandomGenerator random, LocalDate day, String method, BigDecimal net) {
        if (random.nextDouble() >= REFUND_RATE) {
            return null;
        }
        LocalDate nextDay = day.plusDays(1);
        OffsetDateTime at = localTime(nextDay, 11, random.nextInt(60), business.timeZone());
        String reason = business.refundReasons().get(random.nextInt(business.refundReasons().size()));
        return at.isBefore(until) ? new Refund(nextDay, at, method, net, reason) : null;
    }

    /** An hour from 24 on lies in the night after this day. */
    private static OffsetDateTime localTime(LocalDate day, int hour, int minute, ZoneId zone) {
        return day.plusDays(hour / 24).atTime(hour % 24, minute).atZone(zone).toOffsetDateTime();
    }

    /** An index, chosen with these weights. */
    private static int pick(RandomGenerator random, double[] weights) {
        double total = 0;
        for (double weight : weights) {
            total += weight;
        }
        double value = random.nextDouble() * total;
        for (int i = 0; i < weights.length; i++) {
            value -= weights[i];
            if (value < 0) {
                return i;
            }
        }
        return weights.length - 1;
    }
}
