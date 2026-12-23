package com.agenticreporter.sql;

import com.agenticreporter.pack.restaurant.assistant.RestaurantViews;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.sql.CheckedQuery.NameCondition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlGuardTest {

    private final SqlGuard guard = new SqlGuard(new RestaurantViews().viewCatalog());

    /** All queries that a real model has written in the trials: 330 good ones, then two with a second statement. */
    @Test
    void judgesTheRecordedQueriesCorrectly() throws IOException {
        List<String> queries = List.of(Files.readString(Path.of("docs/lab/recorded_queries.sql")).split("(?m)^-- .*\\R")).stream()
                .map(String::strip).filter(query -> !query.isEmpty()).map(query -> query.replaceFirst(";$", "")).toList();
        List<String> refused = new ArrayList<>();
        for (String query : queries) {
            try {
                guard.check(query, true);
            } catch (ReportException e) {
                refused.add(e.getMessage() + "\n   " + query);
            }
        }

        assertThat(queries).hasSize(332);
        assertThat(refused).as(String.join("\n", refused)).hasSize(2).allMatch(reason -> reason.startsWith("Send exactly one SELECT"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // more than one statement, or no SELECT
            "SELECT 1; SELECT 2", "SELECT 1; COMMIT", "DELETE FROM orders", "UPDATE orders SET net = 0", "INSERT INTO orders VALUES (1)", "DROP VIEW orders", "SET statement_timeout = 0",
            "EXPLAIN SELECT 1", "DO $$ BEGIN END $$", "CALL x()", "TRUNCATE orders", "COPY orders TO '/tmp/x'", "VACUUM", "CREATE TABLE x AS SELECT 1", "GRANT ALL ON orders TO x",
            "WITH d AS (DELETE FROM orders RETURNING 1) SELECT * FROM d", "WITH d AS (INSERT INTO orders VALUES (1) RETURNING 1) SELECT * FROM d",
            "WITH d AS (UPDATE orders SET net = 0 RETURNING 1) SELECT * FROM d",
            "SELECT 1) q; COMMIT; SELECT * FROM (SELECT 2",
            // other tables
            "SELECT * FROM sales_order", "SELECT * FROM public.sales_order", "SELECT * FROM ai.orders", "SELECT * FROM card.secret", "SELECT * FROM pg_stat_activity",
            "SELECT * FROM information_schema.tables", "SELECT (SELECT value FROM card.secret)", "SELECT * FROM orders o JOIN app_user u ON true", "TABLE sales_order", "SELECT * FROM names",
            "SELECT 1 FROM orders WHERE EXISTS (SELECT 1 FROM tenant)", "SELECT 1 UNION SELECT id FROM tenant", "SELECT * FROM \"sales_order\"", "SELECT * FROM changes",
            // functions that are not on the list
            "SELECT pg_sleep(10)", "SELECT set_config('app.card', 'x', false)", "SELECT current_setting('app.card')", "SELECT pg_read_file('/etc/passwd')", "SELECT version()",
            "SELECT query_to_xml('select 1', true, false, '')", "SELECT repeat('x', 900000000)", "SELECT open_query('SELECT 1')", "SELECT count(*) FROM orders WHERE pg_sleep(1) IS NULL",
            "SELECT sum(net) FROM orders ORDER BY pg_sleep(1)", "SELECT * FROM pg_ls_dir('.')", "SELECT pg_catalog.pg_sleep(1)", "SELECT pg_catalog.count(*) FROM orders", "SELECT dblink('x', 'y')",
            "SELECT CASE WHEN true THEN pg_sleep(1) END", "SELECT sum(net) OVER (ORDER BY pg_sleep(1)) FROM orders", "SELECT count(*) FILTER (WHERE pg_sleep(1) IS NULL) FROM orders",
            "SELECT ARRAY[pg_sleep(1)]", "SELECT coalesce(NULL, pg_sleep(1))", "SELECT 1 FROM orders LIMIT (SELECT pg_sleep(1))", "SELECT current_user", "SELECT session_user", "SELECT o.ctid FROM orders o", "SELECT 'pg_authid'::regclass",
            "SELECT 1 FROM orders JOIN LATERAL pg_sleep(1) ON true", "SELECT * FROM pg_sleep(1) AS s", "SELECT * FROM orders, dblink('x', 'y') d",
            "SELECT * FROM generate_series(1, pg_sleep(1)) AS g", "SELECT * FROM ROWS FROM (generate_series(1, 2), pg_sleep(1)) AS g", "SELECT string_agg(branch, ',' ORDER BY pg_sleep(1)) FROM orders",
            // tables, locks and loops
            "SELECT * INTO x FROM orders", "SELECT * INTO TEMP orders FROM orders", "SELECT * FROM orders FOR UPDATE", "SELECT * FROM orders FOR SHARE",
            "WITH RECURSIVE r AS (SELECT 1 AS n UNION ALL SELECT n + 1 FROM r) SELECT * FROM r",
            // texts that the parser and PostgreSQL could read differently
            "SELECT E'a\\'' , version() --'", "SELECT 'a\\'", "SELECT $$a$$", "SELECT $x$a$x$", "SELECT U&'d'", "SELECT e'a'", "SELECT 'open", "SELECT B'1'", "SELECT $1", "SELECT ?",
            "", "   ", "please tell me the sales"})
    void refusesAttacks(String sql) {
        assertThatThrownBy(() -> guard.check(sql, true)).isInstanceOfSatisfying(ReportException.class, e -> assertThat(e.error()).isEqualTo(ReportError.SQL_NOT_ALLOWED));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT sum(cost) FROM order_items", "SELECT * FROM order_items", "SELECT i.* FROM order_items i", "SELECT product FROM order_items ORDER BY cost", "SELECT unit_cost FROM products",
            "SELECT count(*) FROM products p JOIN products q USING (unit_cost)", "SELECT o.branch FROM orders o JOIN (SELECT * FROM order_items) i ON true",
            "SELECT count(*) FROM order_items WHERE \"cost\" > 100"})
    void hidesCostsFromUsersWhoMayNotSeeThem(String sql) {
        assertThatThrownBy(() -> guard.check(sql, false)).isInstanceOfSatisfying(ReportException.class, e -> assertThat(e.error()).isEqualTo(ReportError.NOT_ALLOWED));
        assertThat(guard.check(sql, true).sql()).isNotBlank();
    }

    @Test
    void letsEverybodyReadTheRest() {
        assertThat(guard.check("SELECT count(*), sum(net) FROM order_items", false).sql()).isEqualTo("SELECT count(*), sum(net) FROM order_items");
        assertThat(guard.check("SELECT * FROM orders", false).sql()).isNotBlank();
    }

    /** A model writes this to find days or hours without any order. */
    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT d::date AS d FROM generate_series(DATE '2026-12-14', DATE '2026-12-20', INTERVAL '1 day') AS d",
            "WITH hours AS (SELECT h FROM generate_series(10, 22) AS h) SELECT hours.h, count(o.net) FROM hours LEFT JOIN orders o ON o.hour_of_day = hours.h GROUP BY hours.h"})
    void acceptsAListOfDaysOrHours(String sql) {
        assertThat(guard.check(sql, true).sql()).contains("generate_series");
    }

    @Test
    void removesComments() {
        assertThat(guard.check("SELECT 1 /* pg_sleep(1) */ -- ; DROP TABLE x", true).sql()).isEqualTo("SELECT 1");
    }

    @Test
    void findsNamesAndDates() {
        CheckedQuery query = guard.check("SELECT sum(i.net) FROM order_items i WHERE i.product = 'لته' AND category IN ('سالاد', 'دسر') AND business_date >= DATE '2026-12-01'", true);

        assertThat(query.names()).containsExactlyInAnyOrder(new NameCondition("product", "لته"), new NameCondition("category", "سالاد"), new NameCondition("category", "دسر"));
        assertThat(query.hasDateFilter()).isTrue();
        assertThat(guard.check("SELECT sum(net) FROM orders", true).hasDateFilter()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "SELECT branch, sum(net) FROM orders WHERE business_date = '2026-12-01' GROUP BY branch; orders | sum(net) | branch | business_date",
            "WITH b AS (SELECT DISTINCT order_id FROM order_items WHERE product = 'x') SELECT product, count(order_id) FROM order_items GROUP BY product; order_items | count(order_id) | product | product"})
    void makesThePatternOfAQuery(String sql, String pattern) {
        assertThat(guard.check(sql, true).pattern()).isEqualTo(pattern);
    }
}
