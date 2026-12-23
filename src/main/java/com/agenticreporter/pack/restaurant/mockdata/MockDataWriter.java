package com.agenticreporter.pack.restaurant.mockdata;

import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Branch;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.Category;
import com.agenticreporter.pack.restaurant.mockdata.MockBusiness.User;
import com.agenticreporter.pack.restaurant.mockdata.MockOrder.Line;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Writes one business into the tables of the ERP. The caller opens the transaction. */
class MockDataWriter {

    private static final int ORDERS_PER_BATCH = 1_000;
    private static final int ROWS_PER_STATEMENT = 1_000;

    private final JdbcTemplate erp;
    private final long tenantId;
    private final List<MockOrder> waiting = new ArrayList<>(ORDERS_PER_BATCH);

    MockDataWriter(JdbcTemplate erp, long tenantId) {
        this.erp = erp;
        this.tenantId = tenantId;
    }

    /** @param since the time of the last change of names and products: before the first order */
    void writeMasterData(MockBusiness business, OffsetDateTime since) {
        erp.update("INSERT INTO tenant (id, name, amount_unit, time_zone, locale, calendar, week_start) VALUES (?, ?, ?, ?, ?, ?, ?)",
                tenantId, business.name(), business.amountUnit(), business.timeZone().getId(), business.locale(), business.calendar().name(), business.weekStart().getValue());

        for (Branch branch : business.branches()) {
            erp.update("INSERT INTO branch (tenant_id, id, name, kind, time_zone, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                    tenantId, branch.id(), branch.name(), branch.kind(), business.timeZone().getId(), since);
            insert("INSERT INTO employee (tenant_id, id, branch_id, name, display_name, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                    branch.staff().stream().map(e -> row(tenantId, e.id(), branch.id(), e.name(), e.displayName(), since)).toList());
        }
        for (Category category : business.categories()) {
            erp.update("INSERT INTO menu_category (tenant_id, id, name, updated_at) VALUES (?, ?, ?, ?)", tenantId, category.id(), category.name(), since);
            insert("INSERT INTO product (tenant_id, id, category_id, name, price, unit_cost, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    category.products().stream().map(p -> row(tenantId, p.id(), category.id(), p.name(), p.price(), p.unitCost(), since)).toList());
            writeAliases("CATEGORY", category.id(), category.aliases());
            category.products().forEach(product -> writeAliases("PRODUCT", product.id(), product.aliases()));
        }
        insert("INSERT INTO customer (tenant_id, id, full_name) VALUES (?, ?, ?)",
                IntStream.range(0, business.customers().size()).mapToObj(i -> row(tenantId, i + 1L, business.customers().get(i))).toList());

        for (User user : business.users()) {
            erp.update("INSERT INTO app_user (tenant_id, id, login, role, sees_costs) VALUES (?, ?, ?, ?, ?)", tenantId, user.id(), user.login(), user.role(), user.seesCosts());
            insert("INSERT INTO user_branch_access (tenant_id, user_id, branch_id) VALUES (?, ?, ?)",
                    user.branchIds().stream().map(branchId -> row(tenantId, user.id(), branchId)).toList());
        }
    }

    void write(MockOrder order) {
        waiting.add(order);
        if (waiting.size() == ORDERS_PER_BATCH) {
            flush();
        }
    }

    void flush() {
        List<Object[]> orders = new ArrayList<>(), items = new ArrayList<>(), payments = new ArrayList<>(), refunds = new ArrayList<>();
        for (MockOrder order : waiting) {
            orders.add(row(tenantId, order.id(), order.branchId(), order.businessDate(), order.openedAt(), order.closedAt(), order.channel(), order.status().name(),
                    order.employeeId(), order.customerId(), order.guests(), order.subtotal(), order.discount(), order.net(), order.tax(), order.tip(), order.lastChange()));
            for (Line line : order.lines()) {
                items.add(row(tenantId, order.id(), line.productId(), line.quantity(), line.unitPrice(), line.unitCost(), line.gross(), line.discount(), line.net()));
            }
            if (order.payment() != null) {
                payments.add(row(tenantId, order.id(), order.businessDate(), order.payment().method(), order.payment().amount(), order.lastChange()));
            }
            if (order.refund() != null) {
                refunds.add(row(tenantId, order.id(), order.refund().businessDate(), order.refund().method(), order.refund().amount(), order.refund().reason(), order.refund().at()));
            }
        }
        insert("""
                INSERT INTO sales_order (tenant_id, id, branch_id, business_date, opened_at, closed_at, channel, status, employee_id, customer_id, guest_count,
                                         subtotal, discount_total, net_total, tax_total, tip_total, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", orders);
        insert("""
                INSERT INTO order_item (tenant_id, order_id, product_id, quantity, unit_price, unit_cost, gross_amount, discount_amount, net_amount)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""", items);
        insert("INSERT INTO payment (tenant_id, order_id, business_date, method, amount, updated_at) VALUES (?, ?, ?, ?, ?, ?)", payments);
        insert("INSERT INTO refund (tenant_id, order_id, business_date, method, amount, reason, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)", refunds);
        waiting.clear();
    }

    private void writeAliases(String kind, long id, List<String> aliases) {
        insert("INSERT INTO name_alias (tenant_id, kind, entity_id, alias) VALUES (?, ?, ?, ?)", aliases.stream().map(alias -> row(tenantId, kind, id, alias)).toList());
    }

    private void insert(String sql, List<Object[]> rows) {
        erp.batchUpdate(sql, rows, ROWS_PER_STATEMENT, (statement, row) -> {
            for (int i = 0; i < row.length; i++) {
                statement.setObject(i + 1, row[i]);
            }
        });
    }

    private static Object[] row(Object... values) {
        return values;
    }
}
