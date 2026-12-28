package com.agenticreporter.support;

import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.identity.VisibleBranches;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/**
 * Two very small businesses, for tests of the access lock. Alpha has three orders in East and two in West, Beta has one
 * order. Every order has one item with the net amount 100 and the cost 40.
 */
public final class TwoBusinesses {

    public static final long ALPHA = 101, EAST = 1011, WEST = 1012, BETA = 102;
    public static final LocalDate FIRST_DAY = LocalDate.of(2024, 10, 13);
    /** The contents of the access cards, before they are signed. */
    public static final String ALPHA_OWNER = "101:*:2024-10-13", EAST_MANAGER = "101:1011:2024-10-13", BETA_OWNER = "102:*:2024-10-13";

    private TwoBusinesses() {
    }

    public static AccessScope alphaOwner() {
        return scope(ALPHA, "Alpha", VisibleBranches.everyBranch(), true, FIRST_DAY);
    }

    public static AccessScope eastManager() {
        return scope(ALPHA, "Alpha", VisibleBranches.only(List.of(EAST)), false, FIRST_DAY);
    }

    public static AccessScope betaOwner() {
        return scope(BETA, "Beta", VisibleBranches.everyBranch(), true, FIRST_DAY);
    }

    public static AccessScope alphaOwnerSince(LocalDate firstDay) {
        return scope(ALPHA, "Alpha", VisibleBranches.everyBranch(), true, firstDay);
    }

    private static AccessScope scope(long business, String name, VisibleBranches branches, boolean seesCosts, LocalDate firstDay) {
        BusinessProfile profile = new BusinessProfile(business, name, "euro", ZoneId.of("UTC"), Locale.UK, CalendarSystem.GREGORIAN, DayOfWeek.MONDAY, LocalTime.of(4, 0), 800);
        return new AccessScope(business, profile, branches, seesCosts, firstDay);
    }

    /** Can be called by every test: a second call changes nothing. */
    public static void insert() throws SQLException {
        try (Connection shopSystem = TestDatabase.connect("shop_app"); Statement statement = shopSystem.createStatement()) {
            shopSystem.setAutoCommit(false);
            statement.execute("""
                    INSERT INTO tenant (id, name, amount_unit, time_zone, locale) VALUES (101, 'Alpha', 'euro', 'UTC', 'en-GB'), (102, 'Beta', 'euro', 'UTC', 'en-GB')
                    ON CONFLICT DO NOTHING;
                    INSERT INTO branch (id, tenant_id, name, kind, time_zone)
                    VALUES (1011, 101, 'East', 'STORE', 'UTC'), (1012, 101, 'West', 'STORE', 'UTC'), (1021, 102, 'Harbour', 'STORE', 'UTC') ON CONFLICT DO NOTHING;
                    INSERT INTO category (id, tenant_id, name) VALUES (1010, 101, 'Drinks'), (1020, 102, 'Drinks') ON CONFLICT DO NOTHING;
                    INSERT INTO product (id, tenant_id, category_id, name, price, unit_cost) VALUES (1010, 101, 1010, 'Tea', 100, 40), (1020, 102, 1020, 'Secret tea', 100, 40)
                    ON CONFLICT DO NOTHING;
                    INSERT INTO employee (id, tenant_id, branch_id, name, display_name) VALUES (1010, 101, 1011, 'Ann', 'Ann'), (1020, 102, 1021, 'Ben', 'Ben') ON CONFLICT DO NOTHING;
                    INSERT INTO customer (id, tenant_id, branch_id, full_name, email, city, registered_on)
                    VALUES (1, 101, 1011, 'Cleo', 'cleo@example.com', 'Rome', '2026-01-01'), (2, 101, 1011, 'Dan', NULL, 'Rome', '2026-01-02'),
                           (3, 101, 1012, 'Eve', NULL, 'Oslo', '2026-01-03'), (4, 102, 1021, 'Finn', NULL, 'Oslo', '2026-01-04') ON CONFLICT DO NOTHING;
                    INSERT INTO sales_order (id, tenant_id, branch_id, business_date, placed_at, completed_at, channel, status, employee_id, subtotal, net_total)
                    SELECT id, tenant_id, branch_id, day, day + time '10:00', day + time '10:30', 'IN_STORE', 'COMPLETED', employee_id, 100, 100
                    FROM (VALUES (1, 101, 1011, date '2026-11-30', 1010), (2, 101, 1011, '2026-12-01', 1010), (3, 101, 1011, '2026-12-02', 1010),
                                 (4, 101, 1012, '2026-12-01', NULL), (5, 101, 1012, '2026-12-02', NULL), (6, 102, 1021, '2026-12-01', 1020))
                         AS o (id, tenant_id, branch_id, day, employee_id)
                    ON CONFLICT DO NOTHING;
                    INSERT INTO order_item (id, tenant_id, order_id, product_id, quantity, unit_price, unit_cost, gross_amount, net_amount)
                    SELECT id, tenant_id, id, CASE tenant_id WHEN 101 THEN 1010 ELSE 1020 END, 1, 100, 40, 100, 100 FROM sales_order WHERE tenant_id IN (101, 102)
                    ON CONFLICT DO NOTHING;
                    INSERT INTO transaction (id, tenant_id, order_id, business_date, type, method, amount)
                    SELECT id, tenant_id, id, business_date, 'PAYMENT', 'CARD', 100 FROM sales_order WHERE tenant_id IN (101, 102) ON CONFLICT DO NOTHING;
                    """);
            shopSystem.commit();
        }
    }
}
