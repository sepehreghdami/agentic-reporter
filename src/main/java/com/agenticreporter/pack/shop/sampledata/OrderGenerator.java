package com.agenticreporter.pack.shop.sampledata;

import com.agenticreporter.pack.shop.sampledata.SampleShop.Branch;
import com.agenticreporter.pack.shop.sampledata.SampleShop.Employee;
import com.agenticreporter.pack.shop.sampledata.SampleShop.Product;
import com.agenticreporter.pack.shop.sampledata.SampleOrder.Line;
import com.agenticreporter.pack.shop.sampledata.SampleOrder.Payment;
import com.agenticreporter.pack.shop.sampledata.SampleOrder.Refund;
import com.agenticreporter.pack.shop.sampledata.SampleOrder.Status;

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
    private static final double MEMBER_RATE = 0.06;                                     // members of the club get 10% off everything
    private static final BigDecimal MEMBER_DISCOUNT = new BigDecimal("0.10");
    private static final BigDecimal TAX = new BigDecimal("0.10");
    private static final double KNOWN_IN_STORE = 0.25;                                  // customers with an account who buy in the store
    private static final double REFUND_RATE = 0.005;

    private final SampleShop business;
    private final OffsetDateTime until;
    private final long seed;
    private final LocalDate lastDay;

    OrderGenerator(SampleShop business, OffsetDateTime until, long seed) {
        this.business = business;
        this.until = until;
        this.seed = seed;
        this.lastDay = until.atZoneSameInstant(business.timeZone()).toLocalDate();
    }

    /** Hands over the orders one by one, day by day. */
    void generate(LocalDate from, Consumer<SampleOrder> target) {
        long nextId = FIRST_ORDER_ID;
        for (LocalDate day = from; !day.isAfter(lastDay); day = day.plusDays(1)) {
            for (Branch branch : business.branches()) {
                for (SampleOrder order : ordersOf(branch, day, nextId)) {
                    target.accept(order);
                    nextId = order.id() + 1;
                }
            }
        }
    }

    private List<SampleOrder> ordersOf(Branch branch, LocalDate day, long firstId) {
        RandomGenerator random = new SplittableRandom(seed * 1_000_003 + branch.id() * 100_003 + day.toEpochDay());
        double progress = Math.clamp(1 - ChronoUnit.DAYS.between(day, lastDay) / (double) GROWTH_DAYS, 0, 1);
        double mean = branch.ordersPerDay() * branch.weekWeights()[day.getDayOfWeek().getValue() - 1] * (1 - GROWTH * (1 - progress));
        long count = Math.max(0, Math.round(mean + Math.sqrt(mean) * random.nextGaussian()));

        List<OffsetDateTime> times = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int hour = branch.openingHour() + pick(random, branch.hourWeights());
            OffsetDateTime placedAt = localTime(day, hour, random.nextInt(60), business.timeZone());
            if (business.events().takesOrders(branch, day, hour) && placedAt.isBefore(until)) {
                times.add(placedAt);
            }
        }
        times.sort(null);

        List<SampleOrder> orders = new ArrayList<>(times.size());
        for (OffsetDateTime placedAt : times) {
            orders.add(order(random, firstId + orders.size(), branch, day, placedAt, progress));
        }
        return orders;
    }

    private SampleOrder order(RandomGenerator random, long id, Branch branch, LocalDate day, OffsetDateTime placedAt, double progress) {
        String channel = channel(random, branch, progress);
        boolean inStore = channel.equals("IN_STORE");
        Employee employee = branch.staff().get(random.nextInt(branch.staff().size()));
        boolean cancelled = random.nextDouble() < business.events().cancellationRate(employee, day);
        OffsetDateTime completedAt = placedAt.plusMinutes(minutesToHandOver(random, channel));
        Status status = cancelled ? Status.CANCELLED : completedAt.isBefore(until) ? Status.COMPLETED : Status.OPEN;
        boolean hasAccount = !inStore || random.nextDouble() < KNOWN_IN_STORE;
        Long customerId = hasAccount ? customer(random, branch, day) : null;

        List<Line> lines = lines(random, day);
        BigDecimal net = lines.stream().map(Line::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tax = net.multiply(TAX).setScale(2, RoundingMode.HALF_UP);
        BigDecimal shipping = inStore || net.compareTo(business.freeShippingFrom()) >= 0 ? BigDecimal.ZERO : business.shippingFee();

        Payment payment = null;
        Refund refund = null;
        if (status == Status.COMPLETED) {
            payment = new Payment(paymentMethod(random, channel), net.add(tax).add(shipping));
            refund = refund(random, day, payment.method(), net);
        }
        return new SampleOrder(id, branch.id(), day, placedAt, status == Status.COMPLETED ? completedAt : null, channel, status, employee.id(), customerId,
                lines, tax, shipping, payment, refund);
    }

    private List<Line> lines(RandomGenerator random, LocalDate day) {
        DayEvents events = business.events();
        List<Product> range = business.products();
        double[] weights = range.stream().mapToDouble(product -> product.weight() * events.demand(product, day)).toArray();
        int wanted = 1 + pick(random, PRODUCTS_PER_ORDER);
        Set<Product> chosen = new LinkedHashSet<>();
        while (chosen.size() < wanted) {
            chosen.add(range.get(pick(random, weights)));
        }
        for (Product product : List.copyOf(chosen)) {
            OptionalLong second = events.oftenAddedTo(product.id());
            if (second.isPresent() && random.nextDouble() < SECOND_PRODUCT_RATE) {
                range.stream().filter(other -> other.id() == second.getAsLong()).forEach(chosen::add);
            }
        }

        BigDecimal memberDiscount = random.nextDouble() < MEMBER_RATE ? MEMBER_DISCOUNT : BigDecimal.ZERO;
        List<Line> lines = new ArrayList<>(chosen.size());
        for (Product product : chosen) {
            int quantity = 1 + pick(random, PIECES_PER_PRODUCT);
            BigDecimal price = events.price(product, day);
            BigDecimal rate = events.discount(product, day).max(memberDiscount);
            BigDecimal discount = price.multiply(BigDecimal.valueOf(quantity)).multiply(rate).setScale(2, RoundingMode.HALF_UP);
            lines.add(new Line(product.id(), quantity, price, product.unitCost(), discount));
        }
        return lines;
    }

    private String channel(RandomGenerator random, Branch branch, double progress) {
        double app = business.events().appShare(branch, progress);
        double value = random.nextDouble();
        if (value < app) {
            return "APP";
        }
        return value < app + branch.channels().web() ? "WEB" : "IN_STORE";
    }

    /** Until the customer or the carrier has the goods. */
    private static long minutesToHandOver(RandomGenerator random, String channel) {
        double minutes = switch (channel) {
            case "WEB" -> 55 + 13 * random.nextGaussian();
            case "APP" -> 38 + 8 * random.nextGaussian();
            default -> 8 + 2 * random.nextGaussian();
        };
        return Math.max(5, Math.round(minutes));
    }

    /**
     * Some customers come much more often than others. Their numbers grow with the day on which they registered, so a day only
     * has to look at the first ones.
     */
    private static long customer(RandomGenerator random, Branch branch, LocalDate day) {
        int registered = Math.max(1, branch.customersUntil(day));
        return branch.firstCustomerId() + (int) (registered * Math.pow(random.nextDouble(), 1.6));
    }

    private static String paymentMethod(RandomGenerator random, String channel) {
        double value = random.nextDouble();
        if (channel.equals("IN_STORE")) {
            return value < 0.78 ? "CARD" : "CASH";
        }
        return value < 0.64 ? "CARD" : "WALLET";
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
