package com.agenticreporter.data;

import com.agenticreporter.data.ReportsDatabaseException.Reason;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TwoBusinesses;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.agenticreporter.support.TwoBusinesses.alphaOwner;
import static com.agenticreporter.support.TwoBusinesses.alphaOwnerSince;
import static com.agenticreporter.support.TwoBusinesses.betaOwner;
import static com.agenticreporter.support.TwoBusinesses.eastManager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class LockedDatabaseIT {

    private static final String COUNT = "SELECT count(*) AS orders FROM orders";

    @Autowired
    private LockedDatabase database;

    @BeforeEach
    void data() throws SQLException {
        TwoBusinesses.insert();
    }

    @Test
    void readsWithParametersAndSimpleTypes() {
        QueryRows result = database.query(alphaOwner(), new SqlQuery(
                "SELECT business_date, branch, sum(net) AS net, count(*) AS orders, NULL::int AS nothing FROM orders WHERE business_date >= ? AND branch = ? GROUP BY 1, 2 ORDER BY 1",
                List.of(LocalDate.of(2026, 12, 1), "East")));

        assertThat(result.columns()).containsExactly("business_date", "branch", "net", "orders", "nothing");
        assertThat(result.rows()).hasSize(2);
        assertThat(result.rows().getFirst()).containsExactly(LocalDate.of(2026, 12, 1), "East", new BigDecimal("100.00"), 1L, null);
        assertThat(result.complete()).isTrue();
    }

    @Test
    void showsEveryUserOnlyTheOwnRowsWhileManyShareTheConnections() throws Exception {
        Map<AccessScope, Long> expected = Map.of(alphaOwner(), 5L, eastManager(), 3L, betaOwner(), 1L, alphaOwnerSince(LocalDate.of(2026, 12, 2)), 2L);
        List<Future<Boolean>> answers = new ArrayList<>();
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 100; i++) {
                expected.forEach((scope, orders) -> answers.add(threads.submit(() -> orders.equals(database.queryOfModel(scope, COUNT).rows().getFirst().getFirst()))));
            }
        }
        for (Future<Boolean> right : answers) {
            assertThat(right.get()).isTrue();
        }
    }

    @Test
    void usesThePlannerSettingsForReports() {
        assertThat(database.queryOfModel(alphaOwner(), "SELECT current_setting('enable_nestloop') || ' ' || current_setting('jit')").rows().getFirst()).containsExactly("off off");
        assertThat(database.queryOfModel(eastManager(), "SELECT current_setting('enable_nestloop') || ' ' || current_setting('jit')").rows().getFirst()).containsExactly("off off");
    }

    @Test
    void cutsAResultThatHasTooManyRows() {
        QueryRows result = database.queryOfModel(alphaOwner(), "SELECT * FROM generate_series(1, 60000)");

        assertThat(result.rows()).hasSize(50_000);
        assertThat(result.complete()).isFalse();
    }

    @Test
    void saysWhyAQueryFailed() {
        assertFails(alphaOwner(), "SELECT pg_sleep(30)", Reason.TIMEOUT);
        assertFails(alphaOwner(), "SELECT nonsense FROM orders", Reason.REJECTED);
        assertFails(alphaOwner(), "SELECT 1; SELECT 2", Reason.REJECTED);
        assertFails(eastManager(), "SELECT sum(cost) FROM order_items", Reason.REJECTED);
    }

    @Test
    void goesOnAfterAResultThatWasTooLarge() {
        assertFails(alphaOwner(), "SELECT repeat('x', 1000) FROM generate_series(1, 40000)", Reason.TOO_LARGE);

        assertThat(database.queryOfModel(alphaOwner(), COUNT).rows()).containsExactly(List.of(5L));
    }

    private void assertFails(AccessScope scope, String sql, Reason reason) {
        assertThatThrownBy(() -> database.queryOfModel(scope, sql))
                .isInstanceOfSatisfying(ReportsDatabaseException.class, e -> assertThat(e.reason()).isEqualTo(reason));
    }
}
