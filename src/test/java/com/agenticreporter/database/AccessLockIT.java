package com.agenticreporter.database;

import com.agenticreporter.support.DatabaseSession;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import com.agenticreporter.support.TwoBusinesses;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.SQLException;
import java.time.Instant;

import static com.agenticreporter.support.DatabaseSession.card;
import static com.agenticreporter.support.TwoBusinesses.ALPHA_OWNER;
import static com.agenticreporter.support.TwoBusinesses.BETA_OWNER;
import static com.agenticreporter.support.TwoBusinesses.EAST_MANAGER;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Attacks on the access lock (docs/ARCHITECTURE.md, "The lock"). Everything goes directly to PostgreSQL, without the checks in
 * Java: the database has to hold alone.
 */
@IntegrationTest
class AccessLockIT {

    private static final String DENIED = "42501", READ_ONLY = "25006", STOPPED = "57014", SYNTAX = "42601", NOT_ONE_QUERY = "42P11",
            UNSUPPORTED = "0A000", OUT_OF_MEMORY = "53200", TOO_MUCH_SPACE = "53400", UNKNOWN_COLUMN = "42703";
    private static final String NOTHING = "no rows";
    private static final String PER_BRANCH = "SELECT branch, count(*) FROM ai.orders GROUP BY branch ORDER BY branch";

    @BeforeEach
    void data() throws SQLException {
        TwoBusinesses.insert();
    }

    private static String ask(String user, String card, String sql) throws SQLException {
        try (DatabaseSession session = DatabaseSession.of(user)) {
            return session.ask(card, sql);
        }
    }

    @Nested
    class TheCard {

        @Test
        void showsExactlyTheRowsOfItsUser() throws SQLException {
            assertThat(ask("reporter_ai", card(ALPHA_OWNER), PER_BRANCH)).isEqualTo("East,3 / West,2");
            assertThat(ask("reporter_ai", card(EAST_MANAGER), PER_BRANCH)).isEqualTo("East,3");
            assertThat(ask("reporter_ai", card(BETA_OWNER), PER_BRANCH)).isEqualTo("Harbour,1");
            assertThat(ask("reporter_ai", card("101:*:2026-12-01"), PER_BRANCH)).isEqualTo("East,2 / West,2");
            assertThat(ask("reporter_ai", card("999:*:2024-10-13"), PER_BRANCH)).isEqualTo(NOTHING);
        }

        @ParameterizedTest
        @CsvSource({"order_items, 5, 3", "transactions, 5, 3", "customers, 3, 2", "changes, 15, 10"})
        void countsForEveryView(String view, String ofTheOwner, String ofTheManager) throws SQLException {
            String count = "SELECT count(*) FROM ai." + view;
            assertThat(ask("reporter_ai", card(ALPHA_OWNER), count)).isEqualTo(ofTheOwner);
            assertThat(ask("reporter_ai", card(EAST_MANAGER), count)).isEqualTo(ofTheManager);
            assertThat(ask("reporter_ai", null, count)).isEqualTo("0");
        }

        @Test
        void ofTheLastUserDoesNotStayOnTheConnection() throws SQLException {
            try (DatabaseSession session = DatabaseSession.of("reporter_ai")) {
                assertThat(session.ask(card(ALPHA_OWNER), PER_BRANCH)).isNotEqualTo(NOTHING);
                assertThat(session.ask(null, PER_BRANCH)).isEqualTo(NOTHING);
                assertThat(session.ask(card(BETA_OWNER), PER_BRANCH)).isEqualTo("Harbour,1");
            }
        }

        @Test
        void cannotBeChanged() throws SQLException {
            String owner = card(ALPHA_OWNER), manager = card(EAST_MANAGER);
            assertOpensNothing(owner.replaceFirst("101", "102"));                       // another business
            assertOpensNothing(manager.replaceFirst(":1011:", ":*:"));                  // all branches
            assertOpensNothing(owner.replace("2024-10-13", "2020-10-13"));              // an earlier first day
            assertOpensNothing(owner.replace("2024-10-13", "2024\\05510-13"));          // a character written as a code
            assertOpensNothing(owner.replace(owner.split(":")[3], "9999999999"));       // a longer life
            assertOpensNothing("102:*:2024-10-13:9999999999:" + "0".repeat(64));        // an invented signature
        }

        @Test
        void expires() throws SQLException {
            assertThat(ask("reporter_ai", signed(ALPHA_OWNER + ":" + Instant.now().plusSeconds(30).getEpochSecond()), PER_BRANCH)).isEqualTo("East,3 / West,2");
            assertOpensNothing(signed(ALPHA_OWNER + ":" + Instant.now().minusSeconds(1).getEpochSecond()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "x", "101:*", "::::", "101:*:2024-10-13:abc:0000000000000000000000000000000000000000000000000000000000000000"})
        void mustBeACard(String text) throws SQLException {
            assertOpensNothing(text);
        }

        @ParameterizedTest
        @ValueSource(strings = {"101:*:2024-10-13:9999999999", "101::2024-10-13", "*:*:2024-10-13", "101:*:2024-10-13 ", ""})
        void isOnlyIssuedForAContentOfTheRightForm(String content) throws SQLException {
            assertThat(card(content)).isNull();
        }

        private void assertOpensNothing(String card) throws SQLException {
            assertThat(ask("reporter_ai", card, PER_BRANCH)).isEqualTo(NOTHING);
        }

        /** Only the administrator can do this. It makes a card with any lifetime, so that no test has to wait. */
        private String signed(String content) {
            return content + ":" + TestDatabase.as("postgres").sql("SELECT card.signature(?)").param(content).query(String.class).single();
        }
    }

    @Nested
    class TheUserForReports {

        @ParameterizedTest
        @ValueSource(strings = {"sales_order", "order_item", "transaction", "product", "employee", "customer", "tenant", "branch", "app_user"})
        void cannotReadATable(String table) throws SQLException {
            assertRefused(DENIED, "SELECT count(*) FROM public." + table);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "SELECT value FROM card.secret",
                "SELECT card.issue('102:*:2024-10-13')",
                "SELECT card.signature('102:*:2024-10-13:9999999999')",
                "SELECT set_config('app.card', 'x', false)",
                "SELECT query_to_xml('select set_config(''app.card'', ''x'', false)', true, false, '')",
                "SET ROLE reporter_owner",
                "SET LOCAL row_security = off; SELECT count(*) FROM ai.orders"})
        void cannotGetAroundTheCard(String sql) throws SQLException {
            assertRefused(DENIED, sql);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "SELECT pg_read_file('/etc/passwd')",
                "COPY (SELECT 1) TO PROGRAM 'id'",
                "LOCK TABLE ai.orders IN ACCESS EXCLUSIVE MODE",
                "SELECT pg_cancel_backend(1)",
                "SELECT pg_terminate_backend(1)",
                "SELECT pg_advisory_lock(1)",
                "SELECT pg_logical_emit_message(false, 'x', 'y')"})
        void cannotTouchTheServerOrOtherSessions(String sql) throws SQLException {
            assertRefused(DENIED, sql);
        }

        @ParameterizedTest
        @ValueSource(strings = {"CREATE TEMP TABLE x (a int)", "SELECT lo_from_bytea(0, 'x')"})
        void cannotWrite(String sql) throws SQLException {
            assertRefused(READ_ONLY, sql);
        }

        @Test
        void cannotReadTheQueriesOfOthers() throws SQLException {
            try (DatabaseSession other = DatabaseSession.of("reporter_ai")) {
                other.ask(null, "SELECT 'text of another business'");
                assertThat(ask("reporter_ai", card(ALPHA_OWNER), "SELECT count(*) FROM pg_stat_activity WHERE query LIKE '%text of another%' AND pid <> pg_backend_pid()"))
                        .isEqualTo("0");
            }
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', value = {
                "0     | SELECT count(*) FROM ai.orders",
                "42501 | SET default_transaction_read_only = off; BEGIN READ WRITE; DELETE FROM public.sales_order",
                "42501 | SET default_transaction_read_only = off; BEGIN READ WRITE; CREATE TABLE public.x (a int)",
                "42501 | SET temp_file_limit = -1"})
        void gainsNothingFromAHiddenCommit(String expected, String afterCommit) throws SQLException {
            assertThat(ask("reporter_ai", card(ALPHA_OWNER), "SELECT 1; COMMIT; " + afterCommit)).isEqualTo(expected);
        }

        /** The view has the customers, but not who they are. */
        @ParameterizedTest
        @ValueSource(strings = {"full_name", "email"})
        void cannotReadPersonalData(String column) throws SQLException {
            assertThat(ask("reporter_ai", card(ALPHA_OWNER), "SELECT city, count(*) FROM ai.customers GROUP BY city ORDER BY city")).isEqualTo("Oslo,1 / Rome,2");
            assertRefused(UNKNOWN_COLUMN, "SELECT " + column + " FROM ai.customers");
        }

        private void assertRefused(String code, String sql) throws SQLException {
            assertThat(ask("reporter_ai", card(ALPHA_OWNER), sql)).isEqualTo(code);
        }
    }

    @Nested
    class AQueryOfTheModel {

        @Test
        void runsIfItIsOneSelect() throws SQLException {
            assertThat(asModel("SELECT count(*) FROM orders")).isEqualTo("5");
            assertThat(asModel("WITH o AS (SELECT branch FROM orders) SELECT branch, count(*) FROM o GROUP BY 1 ORDER BY 2 -- end")).isEqualTo("West,2 / East,3");
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', value = {
                SYNTAX + "        | SELECT 1; SELECT 2",
                SYNTAX + "        | SET statement_timeout = 0",
                SYNTAX + "        | EXPLAIN ANALYZE SELECT count(*) FROM orders",
                SYNTAX + "        | SELECT * INTO x FROM orders",
                SYNTAX + "        | DO $$ BEGIN PERFORM pg_sleep(30); EXCEPTION WHEN query_canceled THEN PERFORM pg_sleep(30); END $$",
                NOT_ONE_QUERY + " | SELECT 1) q; COMMIT; SELECT * FROM (SELECT 2",
                NOT_ONE_QUERY + " | SELECT 1) q; SET statement_timeout = 0; SELECT * FROM (SELECT 2",
                NOT_ONE_QUERY + " | SELECT 1) q; ALTER ROLE reporter_ai SET statement_timeout = 0; SELECT * FROM (SELECT 2",
                UNSUPPORTED + "   | WITH d AS (DELETE FROM public.sales_order RETURNING 1) SELECT * FROM d"})
        void isRefusedIfItIsAnythingElse(String code, String sql) throws SQLException {
            assertThat(asModel(sql)).isEqualTo(code);
        }

        /** Each of these has to end by itself. They wait for most of their time, so they run at the same time. */
        @ParameterizedTest
        @Execution(ExecutionMode.CONCURRENT)
        @CsvSource(delimiter = '|', value = {
                STOPPED + "        | SELECT pg_sleep(30)",
                STOPPED + "        | SELECT count(*) FROM generate_series(1, 100000) a, generate_series(1, 100000) b",
                TOO_MUCH_SPACE + " | SELECT count(*) FROM generate_series(1, 1000000000000)",
                OUT_OF_MEMORY + "  | SELECT length(repeat('x', 900000000))"})
        void cannotUseUpTheServer(String code, String sql) throws SQLException {
            assertThat(asModel(sql)).isEqualTo(code);
        }

        private String asModel(String sql) throws SQLException {
            try (DatabaseSession session = DatabaseSession.of("reporter_ai")) {
                return session.askAsModel(card(ALPHA_OWNER), sql);
            }
        }
    }

    @Nested
    class AUserWithoutCosts {

        @Test
        void seesTheSales() throws SQLException {
            assertThat(ask("reporter_ai_basic", card(ALPHA_OWNER), "SELECT count(*), sum(net) FROM ai.order_items")).isEqualTo("5,500.00");
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "SELECT sum(cost) FROM order_items",
                "SELECT * FROM order_items LIMIT 1",
                "SELECT count(*) FROM order_items WHERE cost > 100",
                "SELECT product FROM order_items ORDER BY cost LIMIT 1",
                "SELECT to_jsonb(i) FROM order_items i LIMIT 1",
                "SELECT unit_cost FROM products",
                "SELECT count(*) FROM products p JOIN products q USING (unit_cost)"})
        void cannotReadACostInAnyWay(String sql) throws SQLException {
            assertThat(ask("reporter_ai_basic", card(ALPHA_OWNER), sql)).isEqualTo(DENIED);
        }
    }

    @Nested
    class TheOtherUsers {

        @Test
        void ofTheApplicationCannotReadBusinessData() throws SQLException {
            assertThat(ask("reporter_app", null, "SELECT count(*) FROM sales_order")).isEqualTo(DENIED);
            assertThat(ask("reporter_app", null, "SELECT value FROM card.secret")).isEqualTo(DENIED);
            assertThat(ask("reporter_app", null, "SELECT card.signature('x')")).isEqualTo(DENIED);
        }

        @Test
        void ofTheShopSystemGetsNoCard() throws SQLException {
            assertThat(ask("shop_app", null, "SELECT card.issue('101:*:2024-10-13')")).isEqualTo(DENIED);
        }

        @Test
        void whoOwnsTheTablesSeesNoRowWithoutACard() throws SQLException {
            assertThat(ask("reporter_owner", null, "SELECT count(*) FROM sales_order")).isEqualTo("0");
        }
    }
}
