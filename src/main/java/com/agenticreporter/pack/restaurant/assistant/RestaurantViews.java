package com.agenticreporter.pack.restaurant.assistant;

import com.agenticreporter.sql.ViewCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The five views that the assistant may read (V3__views.sql). */
@Configuration(proxyBeanMethods = false)
public class RestaurantViews {

    @Bean
    public ViewCatalog viewCatalog() {
        return new ViewCatalog(Map.of(
                "orders", List.of("order_id", "branch", "business_date", "weekday", "week_start", "month_start", "month_label", "hour_of_day", "channel", "status",
                        "employee", "guests", "minutes_open", "gross", "discount", "net", "tax", "tip", "cancelled_amount"),
                "order_items", List.of("order_id", "branch", "business_date", "weekday", "week_start", "month_start", "month_label", "hour_of_day", "channel",
                        "product", "category", "quantity", "unit_price", "gross", "discount", "net", "cost"),
                "products", List.of("product", "category", "price", "unit_cost", "active"),
                "payments", List.of("order_id", "branch", "business_date", "month_start", "month_label", "method", "amount"),
                "refunds", List.of("order_id", "branch", "business_date", "month_start", "month_label", "method", "amount", "reason")),
                Set.of("cost", "unit_cost"),
                Set.of("business_date", "week_start", "month_start", "month_label"),
                Set.of("product", "category", "branch", "employee"));
    }
}
