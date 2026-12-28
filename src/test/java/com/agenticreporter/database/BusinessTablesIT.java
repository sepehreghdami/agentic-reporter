package com.agenticreporter.database;

import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rules that the tables themselves enforce. Everything happens in a transaction that is rolled back. */
@IntegrationTest
class BusinessTablesIT {

    private static final String FOREIGN_KEY = "23503", CHECK = "23514";

    private Connection shopSystem;

    @BeforeEach
    void twoSmallBusinesses() throws SQLException {
        shopSystem = TestDatabase.connect("shop_app");
        shopSystem.setAutoCommit(false);
        run("""
                INSERT INTO tenant (id, name, amount_unit, time_zone, locale) VALUES (901, 'A', 'euro', 'UTC', 'en-GB'), (902, 'B', 'euro', 'UTC', 'en-GB');
                INSERT INTO branch (id, tenant_id, name, kind, time_zone) VALUES (901, 901, 'A', 'STORE', 'UTC'), (902, 902, 'B', 'STORE', 'UTC');
                INSERT INTO category (id, tenant_id, name) VALUES (901, 901, 'Drinks'), (902, 902, 'Drinks');
                INSERT INTO product (id, tenant_id, category_id, name, price, unit_cost) VALUES (901, 901, 901, 'Tea', 3, 1), (902, 902, 902, 'Tea', 3, 1);
                INSERT INTO sales_order (id, tenant_id, branch_id, business_date, placed_at, completed_at, channel, status)
                VALUES (901, 901, 901, '2026-12-21', '2026-12-21 10:00Z', '2026-12-21 10:30Z', 'IN_STORE', 'COMPLETED');
                """);
    }

    @AfterEach
    void forget() throws SQLException {
        shopSystem.rollback();
        shopSystem.close();
    }

    @Test
    void anItemBelongsToTheSameBusinessAsItsOrderAndItsProduct() {
        assertThatCode(() -> run(item(901, 901))).doesNotThrowAnyException();
        assertRefused(item(901, 902), FOREIGN_KEY);
    }

    @Test
    void anItemOfAnotherBusinessCannotJoinAnOrder() {
        assertRefused(item(902, 902), FOREIGN_KEY);
    }

    @Test
    void aCompletedOrderNeedsATimeOfCompletion() {
        assertRefused("UPDATE sales_order SET completed_at = NULL WHERE id = 901", CHECK);
    }

    @Test
    void theNetAmountIsTheSubtotalWithoutTheDiscount() {
        assertRefused("UPDATE sales_order SET subtotal = 10, discount_total = 2, net_total = 9 WHERE id = 901", CHECK);
    }

    @Test
    void everyDayHasAMonthInBothCalendars() {
        var admin = TestDatabase.as("postgres");

        assertThat(admin.sql("SELECT count(*) FROM calendar_day").query(Integer.class).single()).isEqualTo(2 * 9497);
        assertThat(admin.sql("SELECT calendar || ' ' || month_label FROM calendar_day WHERE on_day = '2026-12-21'").query(String.class).list())
                .containsExactlyInAnyOrder("GREGORIAN 2026-12", "PERSIAN 1405-09");
    }

    private static String item(long business, long product) {
        return "INSERT INTO order_item (tenant_id, order_id, product_id, quantity, unit_price, unit_cost, gross_amount, net_amount) VALUES (%d, 901, %d, 1, 3, 1, 3, 3)"
                .formatted(business, product);
    }

    private void assertRefused(String sql, String expectedState) {
        assertThatThrownBy(() -> run(sql)).isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(expectedState));
    }

    private void run(String sql) throws SQLException {
        try (Statement statement = shopSystem.createStatement()) {
            statement.execute(sql);
        }
    }
}
