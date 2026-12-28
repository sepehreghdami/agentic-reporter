package com.agenticreporter.pack.shop.report;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.AccessScopes;
import com.agenticreporter.reports.Column;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Every report must give the figures of a reference query. The reference queries read the tables, not the views, and were
 * written separately.
 */
@IntegrationTest
class ReportsIT {

    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1), DEC_14 = LocalDate.of(2026, 12, 14), DEC_20 = LocalDate.of(2026, 12, 20), DEC_21 = LocalDate.of(2026, 12, 21);
    private static final String ORDERS = " FROM sales_order o JOIN branch b ON b.tenant_id = o.tenant_id AND b.id = o.branch_id "
            + "LEFT JOIN employee e ON e.tenant_id = o.tenant_id AND e.id = o.employee_id ";
    private static final String ITEMS = " FROM order_item i JOIN sales_order o ON o.tenant_id = i.tenant_id AND o.id = i.order_id JOIN branch b ON b.tenant_id = o.tenant_id AND b.id = o.branch_id "
            + "JOIN product p ON p.tenant_id = i.tenant_id AND p.id = i.product_id JOIN category m ON m.tenant_id = p.tenant_id AND m.id = p.category_id ";
    private static final String TWO_IN_DECEMBER = " o.tenant_id = 2 AND o.business_date BETWEEN '2026-12-01' AND '2026-12-21' ";

    @Autowired
    private AccessScopes accessScopes;
    @Autowired
    private GetSalesUseCase getSales;
    @Autowired
    private GetProductSalesUseCase getProductSales;
    @Autowired
    private GetProfitUseCase getProfit;
    @Autowired
    private GetCancellationsUseCase getCancellations;
    @Autowired
    private GetTransactionsUseCase getTransactions;
    @Autowired
    private ListOrdersUseCase listOrders;

    @Test
    void salesOfAPeriod() {
        assertSame(getSales.execute(december(), owner()),
                "SELECT sum(net_total), count(*), round(sum(net_total) / count(*), 2), sum(discount_total)" + ORDERS + "WHERE status = 'COMPLETED' AND" + TWO_IN_DECEMBER);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "day      | business_date | 1",
            "week     | date_trunc('week', business_date)::date | 1",
            "month    | to_char(business_date, 'YYYY-MM') | 1",
            "weekday  | trim(to_char(business_date, 'Day')) | min(extract(isodow FROM business_date))",
            "hour     | extract(hour FROM placed_at AT TIME ZONE 'Europe/Berlin')::int | 1",
            "branch   | b.name | 2 DESC",
            "channel  | channel | 2 DESC",
            "employee | e.display_name | 2 DESC"})
    void salesPerGroup(String group, String sql, String order) {
        assertSame(getSales.execute(december(group), owner()),
                "SELECT " + sql + ", sum(net_total), count(*), round(sum(net_total) / count(*), 2), sum(discount_total)" + ORDERS
                        + "WHERE status = 'COMPLETED' AND" + TWO_IN_DECEMBER + "GROUP BY 1 ORDER BY " + order);
    }

    @Test
    void salesOfOneBranchChannelAndEmployee() {
        FiguresQuery query = new FiguresQuery(DEC_1, DEC_21, null, null, "day", "Central", "app", "Tom", null, null, null, null, null);

        assertSame(getSales.execute(query, owner()),
                "SELECT business_date, sum(net_total), count(*), round(sum(net_total) / count(*), 2), sum(discount_total)" + ORDERS
                        + "WHERE status = 'COMPLETED' AND channel = 'APP' AND employee_id = 72 AND o.branch_id = 3 AND" + TWO_IN_DECEMBER + "GROUP BY 1 ORDER BY 1");
    }

    @Test
    void salesOfTwoWeeksSideBySide() {
        FiguresQuery query = new FiguresQuery(DEC_14, DEC_20, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), "day", null, null, null, null, null, null, null, null);
        QueryResult result = getSales.execute(query, owner());

        assertThat(result.columns().stream().map(Column::name).toList()).startsWith("day", "previous_day", "sales", "previous_sales", "sales_change", "sales_change_pct");
        assertThat(result.rows()).hasSize(7);
        List<List<Object>> now = getSales.execute(period(DEC_14, DEC_20, "day"), owner()).rows(), before = getSales.execute(period(DEC_14.minusDays(7), DEC_20.minusDays(7), "day"), owner()).rows();
        for (int i = 0; i < 7; i++) {
            BigDecimal sales = (BigDecimal) now.get(i).get(1), previous = (BigDecimal) before.get(i).get(1);
            assertThat(result.rows().get(i).subList(0, 5)).containsExactly(now.get(i).get(0), before.get(i).get(0), sales, previous, sales.subtract(previous));
        }
    }

    @Test
    void aComparisonAlsoShowsWhatIsNoLongerSold() {
        FiguresQuery query = new FiguresQuery(LocalDate.of(2026, 12, 17), DEC_20, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13), "product",
                null, null, null, null, null, "sales_change", "asc", 1);
        QueryResult result = getProductSales.execute(query, owner());

        assertThat(result.rows()).hasSize(1);
        assertThat(result.rows().getFirst().get(0)).isEqualTo("Noise-cancelling headphones");
        assertThat((BigDecimal) result.rows().getFirst().get(1)).isEqualByComparingTo("0");
        assertThat(result.complete()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"product | p.name", "category | m.name", "branch | b.name", "channel | channel"})
    void productSales(String group, String sql) {
        assertSame(getProductSales.execute(december(group), owner()),
                "SELECT " + sql + ", sum(i.net_amount), sum(quantity), count(DISTINCT o.id)" + ITEMS + "WHERE status = 'COMPLETED' AND" + TWO_IN_DECEMBER + "GROUP BY 1 ORDER BY 2 DESC, 1");
    }

    @Test
    void profit() {
        assertSame(getProfit.execute(december(), owner()), """
                SELECT p.name, sum(i.net_amount - quantity * i.unit_cost), sum(i.net_amount), sum(quantity * i.unit_cost),
                       round(sum(i.net_amount - quantity * i.unit_cost) / sum(i.net_amount) * 100, 1), sum(quantity)""" + ITEMS
                + "WHERE status = 'COMPLETED' AND" + TWO_IN_DECEMBER + "GROUP BY 1 ORDER BY 2 DESC, 1");
    }

    @Test
    void cancellations() {
        assertSame(getCancellations.execute(december("employee"), owner()), """
                SELECT e.display_name, sum((status = 'CANCELLED')::int), count(*), round(avg((status = 'CANCELLED')::int) * 100, 1), coalesce(sum(CASE status WHEN 'CANCELLED' THEN net_total END), 0)"""
                + ORDERS + "WHERE status <> 'OPEN' AND" + TWO_IN_DECEMBER + "GROUP BY 1 ORDER BY 2 DESC, 1");
    }

    @Test
    void transactions() {
        assertSame(getTransactions.execute(december("method"), owner()), """
                SELECT method, coalesce(sum(CASE type WHEN 'PAYMENT' THEN amount END), 0), coalesce(sum(CASE type WHEN 'REFUND' THEN amount END), 0),
                       sum(CASE type WHEN 'PAYMENT' THEN amount ELSE -amount END), count(*)
                FROM transaction WHERE tenant_id = 2 AND business_date BETWEEN '2026-12-01' AND '2026-12-21' GROUP BY 1 ORDER BY 2 DESC""");
    }

    @Test
    void ordersOneByOne() {
        QueryResult result = listOrders.execute(new OrdersQuery(DEC_1, DEC_21, null, null, null, null), owner());

        assertThat(result.complete()).isTrue();
        assertSame(result, "SELECT o.id, business_date, extract(hour FROM placed_at AT TIME ZONE 'Europe/Berlin')::int, b.name, channel, e.display_name, customer_id, subtotal, discount_total, net_total"
                + ORDERS + "WHERE status = 'COMPLETED' AND" + TWO_IN_DECEMBER + "ORDER BY 2, 1");
        assertThat(listOrders.execute(new OrdersQuery(DEC_1, DEC_21, "cancelled", null, null, null), owner()).rows())
                .hasSize(count("SELECT count(*)" + ORDERS + "WHERE status = 'CANCELLED' AND" + TWO_IN_DECEMBER));
    }

    @Test
    void aBusinessWithThePersianCalendarHasItsOwnMonthsAndWeeks() {
        AccessScope bookshop = accessScopes.of("bookshop-one-owner");

        assertThat(getSales.execute(period(LocalDate.of(2026, 10, 23), DEC_21, "month"), bookshop).rows()).extracting(List::getFirst).containsExactly("1405-08", "1405-09");
        assertThat(getSales.execute(period(LocalDate.of(2026, 12, 5), DEC_21, "week"), bookshop).rows()).extracting(List::getFirst)
                .containsExactly(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 19));
        assertThat(getSales.execute(period(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 18), "weekday"), bookshop).rows()).extracting(List::getFirst)
                .containsExactly("Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday");
    }

    @Test
    void theHoursAfterMidnightComeLast() {
        assertThat(getSales.execute(december("hour"), accessScopes.of("night-shop-owner")).rows()).extracting(List::getFirst)
                .containsExactly(17L, 18L, 19L, 20L, 21L, 22L, 23L, 0L, 1L);
    }

    @Test
    void aManagerSeesOneBranchAndNoCosts() {
        AccessScope manager = accessScopes.of("gadget-shop-central");

        assertThat(getSales.execute(december("branch"), manager).rows()).extracting(List::getFirst).containsExactly("Central");
        assertFails(() -> getProfit.execute(december(), manager), ReportError.NOT_ALLOWED, "costs");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, null, "North", null, null, null, null, null, null, null), manager), ReportError.UNKNOWN_NAME, "Central");
    }

    @Test
    void notesTellWhatToKnowAboutThePeriod() {
        LocalDate today = LocalDate.of(2026, 12, 22);

        assertThat(getSales.execute(period(DEC_1, today, null), owner()).notes()).containsExactly("2026-12-22 is today and not over; the data ends at 11:28");
        assertThat(getSales.execute(period(DEC_1, DEC_21, null), owner()).notes()).isEmpty();
        assertThat(getSales.execute(period(today.plusDays(1), today.plusDays(2), "day"), owner()).notes()).anyMatch(note -> note.startsWith("No row matches"));
        assertThat(getSales.execute(new FiguresQuery(DEC_1, DEC_21, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null, null, null, null, null, null, null, null), owner()).notes())
                .containsExactly("The two periods differ in length: 21 and 30 days");
    }

    @Test
    void wrongInputsSayWhatToChange() {
        assertFails(() -> getSales.execute(december("moon"), owner()), ReportError.INVALID_INPUT, "group_by is one of day, week, month, weekday, hour, branch, channel, employee");
        assertFails(() -> getSales.execute(period(null, DEC_21, null), owner()), ReportError.INVALID_INPUT, "first and a last day");
        assertFails(() -> getSales.execute(period(DEC_21, DEC_1, null), owner()), ReportError.INVALID_INPUT, "is after");
        assertFails(() -> getSales.execute(period(LocalDate.of(2020, 1, 1), DEC_21, null), owner()), ReportError.RANGE_TOO_LONG, "at most 800 days");
        assertFails(() -> listOrders.execute(new OrdersQuery(LocalDate.of(2026, 9, 1), DEC_21, null, null, null, null), owner()), ReportError.RANGE_TOO_LONG, "at most 92 days");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, null, null, null, null, "Wireless mouse", null, null, null, null), owner()), ReportError.INVALID_INPUT, "no filter product");
        assertFails(() -> getProductSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, null, null, null, null, "Wireles mouse", null, null, null, null), owner()), ReportError.UNKNOWN_NAME, "Wireless mouse");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, null, null, null, "Sara", null, null, null, null, null), owner()), ReportError.UNKNOWN_NAME, "Sara (North)");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, "day", null, null, null, null, null, "profit", null, null), owner()), ReportError.INVALID_INPUT, "order_by is one of day, sales");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sales; DROP TABLE sales_order", "1) --", "' OR '1'='1"})
    void wordsOfTheCallerNeverBecomeSql(String attack) {
        assertFails(() -> getSales.execute(december(attack), owner()), ReportError.INVALID_INPUT, "group_by");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, "day", null, null, null, null, null, attack, null, null), owner()), ReportError.INVALID_INPUT, "order_by");
        assertFails(() -> getSales.execute(new FiguresQuery(DEC_1, DEC_21, null, null, null, attack, null, null, null, null, null, null, null), owner()), ReportError.UNKNOWN_NAME, "There is no branch");
    }

    private AccessScope owner() {
        return accessScopes.of("gadget-shop-owner");
    }

    private static FiguresQuery december() {
        return december(null);
    }

    private static FiguresQuery december(String groupBy) {
        return period(DEC_1, DEC_21, groupBy);
    }

    private static FiguresQuery period(LocalDate from, LocalDate to, String groupBy) {
        return new FiguresQuery(from, to, null, null, groupBy, null, null, null, null, null, null, null, null);
    }

    private static void assertFails(Runnable report, ReportError error, String message) {
        assertThatThrownBy(report::run).isInstanceOfSatisfying(ReportException.class, e -> assertThat(e.error()).isEqualTo(error)).hasMessageContaining(message);
    }

    /** Compares all rows in their order. Numbers count as equal if they have the same value. */
    private static void assertSame(QueryResult result, String reference) {
        List<List<String>> expected = TestDatabase.as("postgres").sql(reference).query((row, number) -> {
            List<Object> values = new ArrayList<>();
            for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                values.add(row.getObject(i));
            }
            return comparable(values);
        }).list();
        assertThat(expected).isNotEmpty();
        assertThat(result.rows().stream().map(ReportsIT::comparable).toList()).isEqualTo(expected);
    }

    private static List<String> comparable(List<Object> row) {
        return row.stream().map(value -> value instanceof Number ? new BigDecimal(value.toString()).stripTrailingZeros().toPlainString() : String.valueOf(value)).toList();
    }

    private static int count(String sql) {
        return TestDatabase.as("postgres").sql(sql).query(Integer.class).single();
    }
}
