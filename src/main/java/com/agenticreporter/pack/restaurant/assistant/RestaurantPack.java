package com.agenticreporter.pack.restaurant.assistant;

import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.agent.Guide;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** What the assistant must know about restaurants and cafés. */
@Component
class RestaurantPack implements BusinessPack {

    private static final List<String> REPORTS = List.of("get_sales", "get_product_sales", "get_profit", "get_cancellations", "get_payments", "list_orders");
    private static final List<String> VALUES = List.of("DINE_IN", "TAKEAWAY", "DELIVERY", "CLOSED", "CANCELLED", "OPEN", "CASH", "CARD", "ONLINE",
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");
    private static final String PREVIOUS = "previous_";
    /** Endings of the columns that a comparison adds, and the keys of their titles. */
    private static final Map<String, String> CHANGES = Map.of("_change_pct", "change.percent", "_change_points", "change.points", "_change", "change");

    private final String dataGuide = Guide.read("restaurant/data_guide.md");
    private final ResourceBundleMessageSource titles = new ResourceBundleMessageSource();

    RestaurantPack() {
        titles.setBasename("restaurant/columns");
        titles.setDefaultEncoding("UTF-8");
        titles.setFallbackToSystemLocale(false);
    }

    @Override
    public String role() {
        return "You are the data analyst of one restaurant business. The owner asks about this business. Answer from its data only, in the language of the question.";
    }

    @Override
    public List<String> reportNames(boolean costs) {
        return REPORTS.stream().filter(report -> costs || !report.equals("get_profit")).toList();
    }

    @Override
    public String dataGuide() {
        return dataGuide;
    }

    @Override
    public Map<String, String> terms() {
        Map<String, String> terms = new LinkedHashMap<>();
        terms.put("sales, revenue, turnover (فروش، درآمد)", "The net amount of closed orders: after discounts, without tax and tips. Refunds are not subtracted.");
        terms.put("gross margin (سود ناخالص)", "Sales minus the cost of the items sold. Wages, rent and other expenses are not in the data.");
        terms.put("net profit (سود خالص)", "Cannot be calculated, because wages, rent and other expenses are not in the data.");
        terms.put("average order value (میانگین سفارش)", "Sales divided by the number of closed orders.");
        terms.put("cancellation rate (نرخ لغو)", "Cancelled orders divided by closed and cancelled orders.");
        terms.put("refund (برگشت پول)", "Money that went back to a guest after the payment. It has its own day and its own view, refunds.");
        terms.put("discount (تخفیف)", "The amount that was taken off closed orders. Sales are already without it.");
        terms.put("dine in, takeaway, delivery (سالن، بیرون‌بر، پیک)", "The values DINE_IN, TAKEAWAY and DELIVERY of the column channel.");
        return terms;
    }

    @Override
    public List<String> nameKinds() {
        return List.of("products", "categories", "branches", "employees");
    }

    @Override
    public Map<String, String> missingDataTopics() {
        Map<String, String> topics = new LinkedHashMap<>();
        topics.put("stock", "inventory");
        topics.put("staff_shifts", "personnel");
        topics.put("wages", "personnel");
        topics.put("expenses", "accounting");
        topics.put("customers", "customer relations");
        topics.put("reservations", "customer relations");
        topics.put("suppliers", "inventory");
        topics.put("weather", "reporting");
        topics.put("competitors", "reporting");
        topics.put("other", "reporting");
        return topics;
    }

    @Override
    public String reportTeam() {
        return "reporting";
    }

    @Override
    public String columnTitle(String column, Locale locale) {
        if (column.startsWith(PREVIOUS)) {
            return titles.getMessage("previous", new Object[]{columnTitle(column.substring(PREVIOUS.length()), locale)}, locale);
        }
        for (Map.Entry<String, String> change : CHANGES.entrySet()) {
            if (column.endsWith(change.getKey())) {
                return titles.getMessage(change.getValue(), new Object[]{columnTitle(column.substring(0, column.length() - change.getKey().length()), locale)}, locale);
            }
        }
        return titles.getMessage("column." + column, null, column.replace('_', ' '), locale);
    }

    @Override
    public Map<String, String> valueTitles(Locale locale) {
        return VALUES.stream().collect(Collectors.toMap(value -> value, value -> titles.getMessage("value." + value, null, locale)));
    }
}
