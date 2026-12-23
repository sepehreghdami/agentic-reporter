-- V3__views.sql: the only things that reports and the assistant can read
CREATE SCHEMA ai;

CREATE VIEW ai.orders WITH (security_barrier = true) AS     -- one row per closed or cancelled order
SELECT o.id AS order_id, b.name AS branch, o.business_date,
       EXTRACT(ISODOW FROM o.business_date)::int AS weekday,                                           -- 1 = Monday
       o.business_date - (EXTRACT(ISODOW FROM o.business_date)::int - t.week_start + 7) % 7 AS week_start,
       c.month_start, c.month_label,                                                                   -- in the calendar of the business
       EXTRACT(HOUR FROM o.opened_at AT TIME ZONE b.time_zone)::int AS hour_of_day,
       o.channel, o.status, e.display_name AS employee,
       -- amounts are NULL for a cancelled order, so SUM and AVG are right without a filter
       CASE WHEN o.status = 'CLOSED' THEN o.guest_count END    AS guests,
       CASE WHEN o.status = 'CLOSED' THEN (EXTRACT(EPOCH FROM o.closed_at - o.opened_at) / 60)::int END AS minutes_open,
       CASE WHEN o.status = 'CLOSED' THEN o.subtotal END       AS gross,
       CASE WHEN o.status = 'CLOSED' THEN o.discount_total END AS discount,
       CASE WHEN o.status = 'CLOSED' THEN o.net_total END      AS net,
       CASE WHEN o.status = 'CLOSED' THEN o.tax_total END      AS tax,
       CASE WHEN o.status = 'CLOSED' THEN o.tip_total END      AS tip,
       CASE WHEN o.status = 'CANCELLED' THEN o.net_total END   AS cancelled_amount
FROM sales_order o
JOIN tenant t        ON t.id = o.tenant_id
JOIN branch b        ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
JOIN calendar_day c  ON c.calendar = t.calendar AND c.on_day = o.business_date
LEFT JOIN employee e ON e.tenant_id = o.tenant_id AND e.id = o.employee_id
WHERE o.status IN ('CLOSED', 'CANCELLED')
  AND o.business_date >= (SELECT first_visible_day());

CREATE VIEW ai.order_items WITH (security_barrier = true) AS    -- one row per item line of a closed order
SELECT i.order_id, b.name AS branch, o.business_date,
       EXTRACT(ISODOW FROM o.business_date)::int AS weekday,
       o.business_date - (EXTRACT(ISODOW FROM o.business_date)::int - t.week_start + 7) % 7 AS week_start,
       c.month_start, c.month_label,
       EXTRACT(HOUR FROM o.opened_at AT TIME ZONE b.time_zone)::int AS hour_of_day,
       o.channel, p.name AS product, m.name AS category, i.quantity, i.unit_price,
       i.gross_amount AS gross, i.discount_amount AS discount, i.net_amount AS net,
       i.quantity * i.unit_cost AS cost
FROM order_item i
JOIN sales_order o   ON o.tenant_id = i.tenant_id AND o.id = i.order_id
JOIN tenant t        ON t.id = o.tenant_id
JOIN branch b        ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
JOIN calendar_day c  ON c.calendar = t.calendar AND c.on_day = o.business_date
JOIN product p       ON p.tenant_id = i.tenant_id AND p.id = i.product_id
JOIN menu_category m ON m.tenant_id = p.tenant_id AND m.id = p.category_id
WHERE o.status = 'CLOSED'
  AND o.business_date >= (SELECT first_visible_day());

CREATE VIEW ai.products WITH (security_barrier = true) AS       -- the menu as it is now
SELECT p.name AS product, m.name AS category, p.price, p.unit_cost, p.active
FROM product p
JOIN menu_category m ON m.tenant_id = p.tenant_id AND m.id = p.category_id;

CREATE VIEW ai.payments WITH (security_barrier = true) AS       -- money that came in, with tax and tips
SELECT y.order_id, b.name AS branch, y.business_date, c.month_start, c.month_label, y.method, y.amount
FROM payment y
JOIN sales_order o   ON o.tenant_id = y.tenant_id AND o.id = y.order_id
JOIN tenant t        ON t.id = o.tenant_id
JOIN branch b        ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
JOIN calendar_day c  ON c.calendar = t.calendar AND c.on_day = y.business_date
WHERE y.business_date >= (SELECT first_visible_day());

CREATE VIEW ai.refunds WITH (security_barrier = true) AS        -- money that went back
SELECT r.order_id, b.name AS branch, r.business_date, c.month_start, c.month_label, r.method, r.amount, r.reason
FROM refund r
JOIN sales_order o   ON o.tenant_id = r.tenant_id AND o.id = r.order_id
JOIN tenant t        ON t.id = o.tenant_id
JOIN branch b        ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
JOIN calendar_day c  ON c.calendar = t.calendar AND c.on_day = r.business_date
WHERE r.business_date >= (SELECT first_visible_day());

CREATE VIEW ai.names WITH (security_barrier = true) AS          -- for the lookup tool
SELECT 'branch' AS kind, b.name, a.alias
FROM branch b LEFT JOIN name_alias a ON a.tenant_id = b.tenant_id AND a.kind = 'BRANCH' AND a.entity_id = b.id
UNION ALL
SELECT 'category', m.name, a.alias
FROM menu_category m LEFT JOIN name_alias a ON a.tenant_id = m.tenant_id AND a.kind = 'CATEGORY' AND a.entity_id = m.id
UNION ALL
SELECT 'product', p.name, a.alias
FROM product p LEFT JOIN name_alias a ON a.tenant_id = p.tenant_id AND a.kind = 'PRODUCT' AND a.entity_id = p.id
UNION ALL
SELECT 'employee', e.display_name, a.alias
FROM employee e
JOIN branch b ON b.tenant_id = e.tenant_id AND b.id = e.branch_id
LEFT JOIN name_alias a ON a.tenant_id = e.tenant_id AND a.kind = 'EMPLOYEE' AND a.entity_id = e.id;

CREATE VIEW ai.changes WITH (security_barrier = true) AS        -- for stored answers: has anything changed? (section 14.2)
SELECT o.business_date, o.updated_at
FROM sales_order o JOIN branch b ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
WHERE o.business_date >= (SELECT first_visible_day())
UNION ALL
SELECT y.business_date, y.updated_at
FROM payment y
JOIN sales_order o ON o.tenant_id = y.tenant_id AND o.id = y.order_id
JOIN branch b      ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
WHERE y.business_date >= (SELECT first_visible_day())
UNION ALL
SELECT r.business_date, r.updated_at
FROM refund r
JOIN sales_order o ON o.tenant_id = r.tenant_id AND o.id = r.order_id
JOIN branch b      ON b.tenant_id = o.tenant_id AND b.id = o.branch_id
WHERE r.business_date >= (SELECT first_visible_day())
UNION ALL                                                       -- names have no day: they count for every period
SELECT CAST(NULL AS date), b.updated_at FROM branch b
UNION ALL
SELECT CAST(NULL AS date), m.updated_at FROM menu_category m
UNION ALL
SELECT CAST(NULL AS date), p.updated_at FROM product p
UNION ALL
SELECT CAST(NULL AS date), e.updated_at
FROM employee e JOIN branch b ON b.tenant_id = e.tenant_id AND b.id = e.branch_id;

-- The entrance for a query of the model. The text is a parameter, so the driver does not split it at a semicolon.
-- PostgreSQL accepts exactly one SELECT here. It refuses SET, COMMIT, ALTER, DO and every second statement.
CREATE FUNCTION ai.open_query(query text) RETURNS refcursor
LANGUAGE plpgsql AS $$
DECLARE
    result refcursor;
BEGIN
    OPEN result NO SCROLL FOR EXECUTE 'SELECT * FROM (' || query || E'\n) q LIMIT 50001';     -- the line break ends a comment
    RETURN result;
END $$;

GRANT USAGE ON SCHEMA ai TO reporter_ai, reporter_ai_basic;
GRANT SELECT ON ALL TABLES IN SCHEMA ai TO reporter_ai;
GRANT SELECT ON ai.orders, ai.payments, ai.refunds, ai.names, ai.changes TO reporter_ai_basic;
GRANT SELECT (order_id, branch, business_date, weekday, week_start, month_start, month_label, hour_of_day,
              channel, product, category, quantity, unit_price, gross, discount, net) ON ai.order_items TO reporter_ai_basic;
GRANT SELECT (product, category, price, active) ON ai.products TO reporter_ai_basic;
