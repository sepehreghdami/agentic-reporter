package com.agenticreporter.pack.shop.assistant;

import com.agenticreporter.sql.ViewCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The five views that the assistant may read (V3__views.sql). */
@Configuration(proxyBeanMethods = false)
public class ShopViews {

    @Bean
    public ViewCatalog viewCatalog() {
        return new ViewCatalog(Map.of(
                "orders", List.of("order_id", "branch", "business_date", "weekday", "week_start", "month_start", "month_label", "hour_of_day", "channel", "status",
                        "employee", "customer_id", "fulfilment_minutes", "gross", "discount", "net", "tax", "shipping", "cancelled_amount"),
                "order_items", List.of("order_id", "branch", "business_date", "weekday", "week_start", "month_start", "month_label", "hour_of_day", "channel",
                        "product", "category", "quantity", "unit_price", "gross", "discount", "net", "cost"),
                "products", List.of("product", "category", "price", "unit_cost", "active"),
                "customers", List.of("customer_id", "branch", "city", "registered_on"),
                "transactions", List.of("order_id", "branch", "business_date", "month_start", "month_label", "type", "method", "amount", "reason")),
                Set.of("cost", "unit_cost"),
                Set.of("business_date", "week_start", "month_start", "month_label", "registered_on"),
                Set.of("product", "category", "branch", "employee"));
    }
}
