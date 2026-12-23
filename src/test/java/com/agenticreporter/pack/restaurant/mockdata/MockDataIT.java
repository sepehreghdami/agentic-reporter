package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.data.LockedDatabase;
import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.identity.VisibleBranches;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * For every user of the mock data, the totals of the views must equal the totals of the tables. The administrator reads
 * the tables, so the two numbers come from two different ways.
 */
@IntegrationTest
class MockDataIT {

    private static final LocalDate FIRST_DAY = LocalDate.of(2024, 10, 13);

    @Autowired
    private LockedDatabase database;

    static List<AccessScope> users() {
        List<AccessScope> scopes = new ArrayList<>();
        for (MockBusiness b : MockBusinesses.all()) {
            BusinessProfile profile = new BusinessProfile(b.id(), b.name(), b.amountUnit(), b.timeZone(), null, b.calendar(), b.weekStart(), LocalTime.of(4, 0), 800);
            for (MockBusiness.User user : b.users()) {
                VisibleBranches branches = user.branchIds().isEmpty() ? VisibleBranches.everyBranch() : VisibleBranches.only(user.branchIds());
                scopes.add(new AccessScope(user.id(), profile, branches, user.seesCosts(), FIRST_DAY));
                scopes.add(new AccessScope(user.id(), profile, branches, user.seesCosts(), LocalDate.of(2026, 12, 1)));
            }
        }
        return scopes;
    }

    @ParameterizedTest
    @MethodSource("users")
    void showsEveryUserTheTotalsOfTheTables(AccessScope scope) {
        String visible = " o.tenant_id = " + scope.business().id()
                + (scope.branches().all() ? "" : " AND o.branch_id = " + scope.branches().ids().getFirst());
        String since = " >= DATE '" + scope.firstVisibleDay() + "'";

        assertThat(view(scope, "SELECT count(*), sum(net), sum(cancelled_amount), sum(discount), sum(tax), sum(tip), sum(guests) FROM orders"))
                .isEqualTo(table("""
                        SELECT count(*), sum(net_total) FILTER (WHERE status = 'CLOSED'), sum(net_total) FILTER (WHERE status = 'CANCELLED'), sum(discount_total) FILTER (WHERE status = 'CLOSED'),
                               sum(tax_total) FILTER (WHERE status = 'CLOSED'), sum(tip_total) FILTER (WHERE status = 'CLOSED'), sum(guest_count) FILTER (WHERE status = 'CLOSED')
                        FROM sales_order o WHERE status <> 'OPEN' AND business_date""" + since + " AND" + visible));
        assertThat(view(scope, "SELECT count(*), sum(net), sum(quantity) FROM order_items"))
                .isEqualTo(table("SELECT count(*), sum(i.net_amount), sum(quantity) FROM order_item i JOIN sales_order o ON o.tenant_id = i.tenant_id AND o.id = i.order_id "
                        + "WHERE o.status = 'CLOSED' AND o.business_date" + since + " AND" + visible));
        for (String money : List.of("payment", "refund")) {
            assertThat(view(scope, "SELECT count(*), sum(amount) FROM " + money + "s"))
                    .isEqualTo(table("SELECT count(*), sum(y.amount) FROM " + money + " y JOIN sales_order o ON o.tenant_id = y.tenant_id AND o.id = y.order_id "
                            + "WHERE y.business_date" + since + " AND" + visible));
        }
    }

    @ParameterizedTest
    @CsvSource({"1, 2000", "2, 13000", "3, 7000", "4, 9000", "5, 11000"})
    void fillsTheTablesOfFiveBusinesses(long business, int atLeast) {
        assertThat(TestDatabase.as("postgres").sql("SELECT count(*) FROM sales_order WHERE tenant_id = ?").param(business).query(Integer.class).single())
                .isGreaterThan(atLeast);
    }

    private String view(AccessScope scope, String sql) {
        return database.query(scope, new SqlQuery(sql, List.of())).rows().getFirst().toString();
    }

    private static String table(String sql) {
        return TestDatabase.as("postgres").sql(sql).query((row, number) -> {
            List<Object> values = new ArrayList<>();
            for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                values.add(row.getObject(i));
            }
            return values.toString();
        }).single();
    }
}
