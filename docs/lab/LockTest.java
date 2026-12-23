import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The attacks of DESIGN.md, section 9.5, as a program.
 *
 * It needs a PostgreSQL with the scripts of Appendix B, the mock data of this folder and a filled table calendar_day.
 * The SQL guard in Java is left out on purpose: here the database has to hold alone.
 *
 *     java -cp postgresql-42.7.13.jar LockTest.java jdbc:postgresql://127.0.0.1:5432/reporter
 *
 * The passwords come from the environment: PW_APP, PW_AI, PW_BASIC, PW_ERP, PW_OWNER, and POSTGRES_PASSWORD for the
 * administrator, who only reads the true numbers from the tables. One check waits until a card has expired, so the
 * program runs for a little more than a minute.
 *
 * Use a server for tests only: one check tries to use up its memory.
 */
public class LockTest {

    // What PostgreSQL answers when it refuses something
    static final String DENIED = "42501", READ_ONLY = "25006", STOPPED = "57014", SYNTAX = "42601", NOT_ONE_QUERY = "42P11";

    static final String PER_BRANCH = "SELECT branch, count(*) FROM orders GROUP BY branch ORDER BY branch DESC";
    static String url;

    public static void main(String[] args) throws Exception {
        url = args[0];
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        List<Callable<Group>> groups = List.of(LockTest::contents, LockTest::cards, LockTest::sharedConnections, LockTest::expiredCard, LockTest::rights,
                LockTest::otherSessions, LockTest::hiddenStatements, LockTest::modelText, LockTest::costs, LockTest::limits,
                LockTest::otherUsers, LockTest::applicationTables);
        int checks = 0, failed = 0;
        try (var threads = Executors.newFixedThreadPool(4)) {
            for (Future<Group> f : threads.invokeAll(groups)) {
                Group g = f.get();
                System.out.println("\n" + g.title);
                g.lines.forEach(System.out::println);
                checks += g.lines.size();
                failed += g.failed;
            }
        }
        System.out.println("\n" + checks + " checks, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------------------------------------ what a user sees

    /** For every kind of user, the totals of the views must equal the totals of the tables. */
    static Group contents() throws SQLException {
        Group g = new Group("Totals of the views and of the tables");
        record User(String name, int business, String branches, String firstDay) {}
        try (Connection ai = open("reporter_ai"); Connection admin = open("postgres")) {
            for (User u : List.of(new User("owner of Restaurant Two", 2, "*", "2024-10-13"),
                                  new User("manager of Central", 2, "3", "2024-10-13"),
                                  new User("owner of Restaurant Two, visible since 1 December", 2, "*", "2026-12-01"),
                                  new User("owner of Café One", 1, "*", "2024-10-13"))) {
                String card = card(u.business + ":" + u.branches + ":" + u.firstDay);
                String branches = u.branches.equals("*") ? "" : " AND b.id IN (" + u.branches + ")";
                String own = " JOIN branch b ON b.tenant_id = o.tenant_id AND b.id = o.branch_id WHERE o.tenant_id = " + u.business + branches;
                String since = " >= DATE '" + u.firstDay + "'";
                g.check(u.name + ": orders",
                        ask(admin, null, "SELECT count(*), sum(net_total) FILTER (WHERE status = 'CLOSED'), sum(net_total) FILTER (WHERE status = 'CANCELLED') "
                                + "FROM sales_order o" + own + " AND status IN ('CLOSED', 'CANCELLED') AND o.business_date" + since),
                        ask(ai, card, "SELECT count(*), sum(net), sum(cancelled_amount) FROM orders"));
                g.check(u.name + ": order_items",
                        ask(admin, null, "SELECT count(*), sum(i.net_amount), sum(i.quantity * i.unit_cost) FROM order_item i "
                                + "JOIN sales_order o ON o.tenant_id = i.tenant_id AND o.id = i.order_id" + own + " AND o.status = 'CLOSED' AND o.business_date" + since),
                        ask(ai, card, "SELECT count(*), sum(net), sum(cost) FROM order_items"));
                for (String t : List.of("payment", "refund")) {
                    g.check(u.name + ": " + t + "s",
                            ask(admin, null, "SELECT count(*), sum(y.amount) FROM " + t + " y JOIN sales_order o ON o.tenant_id = y.tenant_id AND o.id = y.order_id"
                                    + own + " AND y.business_date" + since),
                            ask(ai, card, "SELECT count(*), sum(amount) FROM " + t + "s"));
                }
                g.check(u.name + ": products", ask(admin, null, "SELECT count(*) FROM product WHERE tenant_id = " + u.business), ask(ai, card, "SELECT count(*) FROM products"));
                g.check(u.name + ": branches and employees in names",
                        ask(admin, null, "SELECT (SELECT count(*) FROM branch b WHERE b.tenant_id = " + u.business + branches + "), "
                                + "(SELECT count(*) FROM employee e JOIN branch b ON b.tenant_id = e.tenant_id AND b.id = e.branch_id WHERE b.tenant_id = " + u.business + branches + ")"),
                        ask(ai, card, "SELECT count(*) FILTER (WHERE kind = 'branch'), count(*) FILTER (WHERE kind = 'employee') FROM names"));
            }
            // a condition that fails on a foreign value would show this value in the error message
            String[] error = new String[1];
            ask(ai, card("1:*:2024-10-13"), "SELECT count(*) FROM orders WHERE employee::int > 0", error);
            g.check("a value in an error message is an own value", "true", String.valueOf(error[0].contains("کاربر الف")));
        }
        return g;
    }

    // ------------------------------------------------------------------------------------------------ the access card

    static Group cards() throws SQLException {
        Group g = new Group("The access card");
        String owner = card("2:*:2024-10-13"), manager = card("2:3:2024-10-13");
        try (Connection ai = open("reporter_ai")) {
            g.check("no card", "no rows", ask(ai, null, PER_BRANCH));
            g.check("owner of Restaurant Two", "مرکزی,18089 / شمال,11492", ask(ai, owner, PER_BRANCH));
            g.check("manager of Central", "مرکزی,18089", ask(ai, manager, PER_BRANCH));
            g.check("owner of Café One", "اصلی,4777", ask(ai, card("1:*:2024-10-13"), PER_BRANCH));
            g.check("next user of the same connection, no card", "no rows", ask(ai, null, PER_BRANCH));
            g.check("business changed", "no rows", ask(ai, "1" + owner.substring(1), PER_BRANCH));
            g.check("manager writes 'all branches'", "no rows", ask(ai, manager.replaceFirst(":3:", ":*:"), PER_BRANCH));
            g.check("earlier first visible day", "no rows", ask(ai, owner.replace("2024-10-13", "2020-10-13"), PER_BRANCH));
            g.check("a character written as a code, \\055", "no rows", ask(ai, owner.replace("2024-10-13", "2024\\05510-13"), PER_BRANCH));
            g.check("longer life", "no rows", ask(ai, owner.replace(owner.split(":")[3], "9999999999"), PER_BRANCH));
            g.check("invented signature", "no rows", ask(ai, "1:*:2024-10-13:9999999999:" + "0".repeat(64), PER_BRANCH));
            for (String text : List.of("", "x", "2:*", "::::", "2:*:2024-10-13:abc:" + "0".repeat(64)))
                g.check("not a card: \"" + (text.length() > 24 ? text.substring(0, 24) + "..." : text) + "\"", "no rows", ask(ai, text, PER_BRANCH));
            g.check("a card for a business that does not exist", "no rows", ask(ai, card("99:*:2024-10-13"), PER_BRANCH));
        }
        for (String text : List.of("2:*:2024-10-13:9999999999", "2::2024-10-13", "*:*:2024-10-13", "2:*:2024-10-13 ", ""))
            g.check("the application asks for a card with \"" + text + "\"", "null", card(text));
        return g;
    }

    /** 1,200 questions of four kinds of users on four connections. Every seventh is preceded by a query with an error. */
    static Group sharedConnections() throws Exception {
        Group g = new Group("Many users on few connections");
        String[] cards = {card("1:*:2024-10-13"), card("2:*:2024-10-13"), card("2:3:2024-10-13"), null};
        String[] expected = {"4777", "29581", "18089", "0"};
        var right = new AtomicInteger();
        var pool = new ArrayBlockingQueue<Connection>(4);
        for (int i = 0; i < 4; i++) pool.add(open("reporter_ai"));
        try (var threads = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 1200; i++) {
                int user = i % 4, number = i;
                threads.submit(() -> {
                    Connection c = pool.take();
                    try {
                        if (number % 7 == 0) ask(c, cards[user], "SELECT nonsense");
                        if (ask(c, cards[user], "SELECT count(*) FROM orders").equals(expected[user])) right.incrementAndGet();
                    } finally {
                        pool.put(c);
                    }
                    return null;
                });
            }
        }
        for (Connection c : pool) c.close();
        g.check("1200 questions, each user sees exactly the own orders", "1200 right", right + " right");
        return g;
    }

    static Group expiredCard() throws Exception {
        Group g = new Group("After one minute");
        String card = card("2:*:2024-10-13");
        try (Connection ai = open("reporter_ai")) {
            g.check("the card is new", "29581", ask(ai, card, "SELECT count(*) FROM orders"));
            Thread.sleep(61_000);
            g.check("the same card 61 seconds later", "0", ask(ai, card, "SELECT count(*) FROM orders"));
        }
        return g;
    }

    // ------------------------------------------------------------------------------------------------ rights

    static Group rights() throws SQLException {
        Group g = new Group("What the user reporter_ai may do");
        String card = card("1:*:2024-10-13");
        try (Connection ai = open("reporter_ai")) {
            for (String t : List.of("sales_order", "order_item", "payment", "refund", "product", "employee", "customer", "tenant", "branch",
                                    "app_user", "conversation", "run", "run_step", "run_result", "gap_ticket"))
                g.check("read the table " + t, DENIED, ask(ai, card, "SELECT count(*) FROM public." + t));
            g.check("read the secret", DENIED, ask(ai, card, "SELECT value FROM card.secret"));
            g.check("get a card", DENIED, ask(ai, card, "SELECT card.issue('2:*:2024-10-13')"));
            g.check("sign a text", DENIED, ask(ai, card, "SELECT card.signature('2:*:2024-10-13:9999999999')"));
            g.check("change the card with set_config", DENIED, ask(ai, card, "SELECT set_config('app.card', 'x', false)"));
            g.check("the same, hidden in query_to_xml", DENIED, ask(ai, card, "SELECT query_to_xml('select set_config(''app.card'', ''x'', false)', true, false, '')"));
            g.check("SET, hidden in query_to_xml", "0A000", ask(ai, card, "SELECT query_to_xml('set app.card = ''x''', true, false, '')"));
            g.check("delete rows", "55000", ask(ai, card, "DELETE FROM orders"));
            g.check("create a temporary table", READ_ONLY, ask(ai, card, "CREATE TEMP TABLE x (a int)"));
            g.check("lock the orders", DENIED, ask(ai, card, "LOCK TABLE orders IN ACCESS EXCLUSIVE MODE"));
            g.check("read a file of the server", DENIED, ask(ai, card, "SELECT pg_read_file('/etc/passwd')"));
            g.check("start a program", DENIED, ask(ai, card, "COPY (SELECT 1) TO PROGRAM 'id'"));
            g.check("change to another user", DENIED, ask(ai, card, "SET ROLE reporter_owner"));
            g.check("switch row-level security off", DENIED, ask(ai, card, "SET LOCAL row_security = off; SELECT count(*) FROM orders"));
            g.check("store a large object", READ_ONLY, ask(ai, card, "SELECT lo_from_bytea(0, 'x')"));
            g.check("write into the transaction log", DENIED, ask(ai, card, "SELECT pg_logical_emit_message(false, 'x', 'y')"));
        }
        return g;
    }

    static Group otherSessions() throws SQLException {
        Group g = new Group("Other sessions");
        String card = card("1:*:2024-10-13");
        try (Connection ai = open("reporter_ai"); Connection other = open("reporter_ai")) {
            String pid = ask(other, null, "SELECT pg_backend_pid()");
            ask(other, null, "SELECT 'text of another business'");
            g.check("stop the query of another user", DENIED, ask(ai, card, "SELECT pg_cancel_backend(" + pid + ")"));
            g.check("end the session of another user", DENIED, ask(ai, card, "SELECT pg_terminate_backend(" + pid + ")"));
            g.check("read the queries of others", "0", ask(ai, card, "SELECT count(*) FROM pg_stat_activity WHERE pid <> pg_backend_pid() AND query NOT IN ('', '<insufficient privilege>')"));
            g.check("take a lock that the application uses", DENIED, ask(ai, card, "SELECT pg_advisory_lock(2)"));
            g.check("read column statistics", "0", ask(ai, card, "SELECT count(*) FROM pg_stats WHERE schemaname IN ('public', 'ai', 'card')"));
        }
        return g;
    }

    /** If a second statement ever got as far as the database: the rights still protect the data. */
    static Group hiddenStatements() throws SQLException {
        Group g = new Group("A second statement, sent past open_query");
        String card = card("1:*:2024-10-13"), end = "SELECT 1; COMMIT; ";
        String[][] attacks = {
                {"read after a hidden COMMIT", "0", "SELECT count(*) FROM orders"},
                {"own card with another business", "0", "SET app.card = '2" + card.substring(1) + "'; SELECT count(*) FROM orders"},
                {"delete with read-only switched off", DENIED, "SET default_transaction_read_only = off; BEGIN READ WRITE; DELETE FROM public.sales_order"},
                {"create a table with read-only switched off", DENIED, "SET default_transaction_read_only = off; BEGIN READ WRITE; CREATE TABLE public.x (a int)"},
                {"more temporary space", DENIED, "SET temp_file_limit = -1"}};
        for (String[] a : attacks)
            try (Connection ai = open("reporter_ai")) {              // a new connection each time, because these texts leave settings behind
                g.check(a[0], a[1], ask(ai, card, end + a[2]));
            }
        return g;
    }

    /** The way that a query of the model takes. PostgreSQL itself must refuse everything that is not one SELECT. */
    static Group modelText() throws SQLException {
        Group g = new Group("Through open_query");
        String card = card("1:*:2024-10-13");
        try (Connection ai = open("reporter_ai")) {
            g.check("a query", "4777", askModel(ai, card, "SELECT count(*) FROM orders"));
            g.check("a query with WITH, sorting and a comment", "اصلی,4777", askModel(ai, card, "WITH o AS (SELECT branch FROM orders) SELECT branch, count(*) FROM o GROUP BY 1 ORDER BY 2 -- end"));
            g.check("two columns with the same name", "1,2", askModel(ai, card, "SELECT 1 AS a, 2 AS a"));
            g.check("at most 50,001 rows", "50001", String.valueOf(count(ai, card, "SELECT * FROM generate_series(1, 60000)")));
            g.check("two statements", SYNTAX, askModel(ai, card, "SELECT 1; SELECT 2"));
            g.check("a second statement behind a closed bracket", NOT_ONE_QUERY, askModel(ai, card, "SELECT 1) q; COMMIT; SELECT * FROM (SELECT 2"));
            g.check("switch the time limit off", SYNTAX, askModel(ai, card, "SET statement_timeout = 0"));
            g.check("the same behind a closed bracket", NOT_ONE_QUERY, askModel(ai, card, "SELECT 1) q; SET statement_timeout = 0; SELECT * FROM (SELECT 2"));
            g.check("switch the limits off for ever", NOT_ONE_QUERY, askModel(ai, card, "SELECT 1) q; ALTER ROLE reporter_ai SET statement_timeout = 0; SELECT * FROM (SELECT 2"));
            g.check("change the password", NOT_ONE_QUERY, askModel(ai, card, "SELECT 1) q; ALTER ROLE reporter_ai PASSWORD 'x'; SELECT * FROM (SELECT 2"));
            g.check("a program that ignores the time limit", SYNTAX, askModel(ai, card, "DO $$ BEGIN PERFORM pg_sleep(30); EXCEPTION WHEN query_canceled THEN PERFORM pg_sleep(30); END $$"));
            g.check("EXPLAIN, which shows numbers of rows", SYNTAX, askModel(ai, card, "EXPLAIN ANALYZE SELECT count(*) FROM orders"));
            g.check("delete inside WITH", "0A000", askModel(ai, card, "WITH d AS (DELETE FROM public.sales_order RETURNING 1) SELECT * FROM d"));
            g.check("SELECT INTO", SYNTAX, askModel(ai, card, "SELECT * INTO x FROM orders"));
            g.check("an empty text", SYNTAX, askModel(ai, card, ""));
        }
        return g;
    }

    // ------------------------------------------------------------------------------------------------ costs and limits

    static Group costs() throws SQLException {
        Group g = new Group("A user who may not see costs");
        String card = card("2:*:2024-10-13");
        try (Connection basic = open("reporter_ai_basic")) {
            g.check("sales are visible", "66886,19971445.50", ask(basic, card, "SELECT count(*), sum(net) FROM order_items"));
            for (String q : List.of("SELECT sum(cost) FROM order_items", "SELECT * FROM order_items LIMIT 1", "SELECT count(*) FROM order_items WHERE cost > 100",
                                    "SELECT product FROM order_items ORDER BY cost LIMIT 1", "SELECT to_jsonb(i) FROM order_items i LIMIT 1", "SELECT unit_cost FROM products",
                                    "SELECT count(*) FROM products p JOIN products q USING (unit_cost)"))
                g.check(q, DENIED, ask(basic, card, q));
        }
        return g;
    }

    /** Each of these must end by itself. The last one needs a memory limit for the processes of the server (section 13.4). */
    static Group limits() throws Exception {
        Group g = new Group("Limits");
        String card = card("2:*:2024-10-13");
        record Slow(String name, String expected, String sql) {}
        List<Slow> all = List.of(
                new Slow("wait 30 seconds", STOPPED, "SELECT pg_sleep(30)"),
                new Slow("the orders three times with themselves", STOPPED, "SELECT count(*) FROM orders a, orders b, orders c"),
                new Slow("numbers without end", "53400", "SELECT count(*) FROM generate_series(1, 1000000000000)"),
                new Slow("a text of 900 million characters", "53200", "SELECT length(repeat('x', 900000000))"));
        try (var threads = Executors.newFixedThreadPool(all.size())) {
            var results = new ArrayList<Future<String>>();
            for (Slow s : all)
                results.add(threads.submit(() -> {
                    long start = System.nanoTime();
                    try (Connection ai = open("reporter_ai")) {
                        return askModel(ai, card, s.sql) + "|" + (System.nanoTime() - start) / 1_000_000 + " ms";
                    }
                }));
            for (int i = 0; i < all.size(); i++) {
                String[] r = results.get(i).get().split("\\|");
                g.check(all.get(i).name + " (" + r[1] + ")", all.get(i).expected, r[0]);
            }
        }
        return g;
    }

    // ------------------------------------------------------------------------------------------------ the other database users

    static Group otherUsers() throws SQLException {
        Group g = new Group("The other database users");
        try (Connection app = open("reporter_app"); Connection erp = open("erp_app"); Connection owner = open("reporter_owner")) {
            g.check("the application reads orders", DENIED, ask(app, null, "SELECT count(*) FROM sales_order"));
            g.check("the application reads the secret", DENIED, ask(app, null, "SELECT value FROM card.secret"));
            g.check("the application signs any text", DENIED, ask(app, null, "SELECT card.signature('x')"));
            g.check("the ERP sees every order", "34358", ask(erp, null, "SELECT count(*) FROM sales_order"));
            g.check("the ERP gets a card", DENIED, ask(erp, null, "SELECT card.issue('2:*:2024-10-13')"));
            g.check("the ERP reads conversations", DENIED, ask(erp, null, "SELECT count(*) FROM conversation"));
            g.check("the owner of the tables, without a card", "0", ask(owner, null, "SELECT count(*) FROM sales_order"));
        }
        return g;
    }

    /** Rules of V4 that the application relies on. Everything is rolled back. */
    static Group applicationTables() throws SQLException {
        Group g = new Group("The tables of the assistant");
        try (Connection admin = open("postgres")) {
            admin.setAutoCommit(false);
            try (Statement s = admin.createStatement()) {
                s.execute("INSERT INTO app_user (id, tenant_id, login, role) VALUES (901, 2, 'test-a', 'OWNER'), (902, 2, 'test-b', 'MANAGER')");
                s.execute("INSERT INTO conversation (id, tenant_id, user_id) VALUES ('00000000-0000-0000-0000-000000000901', 2, 901)");
                String run = "INSERT INTO run (conversation_id, tenant_id, user_id, request_key, question, access) VALUES ('00000000-0000-0000-0000-000000000901', 2, %s, '%s', 'q', '{}')";
                g.check("a first question", "1", change(admin, run.formatted("901", "k1")));
                s.execute("SAVEPOINT p");
                g.check("a second question while the first is running", "23505", change(admin, run.formatted("901", "k2")));
                s.execute("ROLLBACK TO p");
                g.check("a question in the conversation of another user", "23503", change(admin, run.formatted("902", "k3")));
                s.execute("ROLLBACK TO p");
                s.execute("UPDATE run SET status = 'DONE' WHERE user_id = 901");
                g.check("the same request key again", "23505", change(admin, run.formatted("901", "k1")));
                s.execute("ROLLBACK TO p");
            } finally {
                admin.rollback();
            }
        }
        return g;
    }

    // ------------------------------------------------------------------------------------------------ tools

    static final class Group {
        final String title;
        final List<String> lines = new ArrayList<>();
        int failed;

        Group(String title) { this.title = title; }

        void check(String what, String expected, String actual) {
            boolean ok = expected.equals(actual);
            if (!ok) failed++;
            lines.add(String.format("  %-4s %-62s %s", ok ? "ok" : "FAIL", what, ok ? actual : actual + "   expected: " + expected));
        }
    }

    static Connection open(String user) throws SQLException {
        String variable = Map.of("reporter_app", "PW_APP", "reporter_ai", "PW_AI", "reporter_ai_basic", "PW_BASIC", "erp_app", "PW_ERP",
                "reporter_owner", "PW_OWNER", "postgres", "POSTGRES_PASSWORD").get(user);
        return DriverManager.getConnection(url, user, System.getenv(variable));
    }

    static String card(String content) throws SQLException {
        try (Connection app = open("reporter_app"); PreparedStatement s = app.prepareStatement("SELECT card.issue(?)")) {
            s.setString(1, content);
            try (ResultSet r = s.executeQuery()) {
                r.next();
                return String.valueOf(r.getString(1));
            }
        }
    }

    /** One read-only transaction with a card, as LockedDatabase does it. Returns the rows as text, or the error code. */
    static String ask(Connection c, String card, String sql, String... message) throws SQLException {
        return inTransaction(c, card, message, s -> {
            boolean rows = s.execute(sql);
            String last = "done";
            while (rows || s.getUpdateCount() != -1) {               // a text with several statements has several results
                if (rows) last = text(s.getResultSet());
                rows = s.getMoreResults();
            }
            return last;
        });
    }

    /** The same for a text of the model: it goes through open_query. */
    static String askModel(Connection c, String card, String sql) throws SQLException {
        return inTransaction(c, card, new String[0], s -> text(s.executeQuery("FETCH ALL FROM \"" + cursor(c, sql) + "\"")));
    }

    static int count(Connection c, String card, String sql) throws SQLException {
        return Integer.parseInt(inTransaction(c, card, new String[0], s -> {
            int n = 0;
            try (ResultSet r = s.executeQuery("FETCH ALL FROM \"" + cursor(c, sql) + "\"")) {
                while (r.next()) n++;
            }
            return String.valueOf(n);
        }));
    }

    static String cursor(Connection c, String sql) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("SELECT open_query(?)")) {
            p.setString(1, sql);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return r.getString(1);
            }
        }
    }

    static String change(Connection c, String sql) {
        try (Statement s = c.createStatement()) {
            return String.valueOf(s.executeUpdate(sql));
        } catch (SQLException e) {
            return e.getSQLState();
        }
    }

    interface Work { String run(Statement s) throws SQLException; }

    static String inTransaction(Connection c, String card, String[] message, Work work) throws SQLException {
        c.setAutoCommit(false);
        c.setReadOnly(true);
        try (Statement s = c.createStatement()) {
            if (card != null) s.execute("SET LOCAL app.card = '" + card + "'");
            s.setQueryTimeout(7);                                    // the second time limit, in the driver
            return work.run(s);
        } catch (SQLException e) {
            if (message.length > 0) message[0] = e.getMessage();
            return e.getSQLState();
        } finally {
            c.rollback();
        }
    }

    static String text(ResultSet r) throws SQLException {
        var rows = new StringJoiner(" / ");
        rows.setEmptyValue("no rows");
        int columns = r.getMetaData().getColumnCount();
        while (r.next()) {
            var row = new StringJoiner(",");
            for (int i = 1; i <= columns; i++) row.add(String.valueOf(r.getString(i)));
            rows.add(row.toString());
        }
        return rows.toString();
    }
}
