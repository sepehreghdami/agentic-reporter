-- Queries that a real model wrote in trials, on views like those of the shop pack. The names of products, branches and people were
-- replaced when the sample domain changed. They are in Persian and in English. Test data for the SQL guard.
-- Part 1: 330 valid queries. The guard must accept them.
-- Part 2: 2 queries with a second statement. The guard must refuse them.

-- 1
SELECT business_date, sum(amount), count(*) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date='2026-12-21' GROUP BY 1;

-- 2
SELECT branch, count(*) n, sum(net) net, round(sum(net)/count(*),1) aov FROM orders WHERE status='COMPLETED' AND business_date='2026-12-21' GROUP BY 1;

-- 3
SELECT round(sum(net)/4,0) avg_net, round(count(*)/4.0,1) avg_n, round(100*(110822/(sum(net)/4)-1),1) pct, round(100*(110822.0/100669-1),1) pct_prev FROM orders WHERE status='COMPLETED' AND business_date IN ('2026-12-14','2026-12-07','2026-11-30','2026-11-23');

-- 4
SELECT product, category, price, unit_cost, active FROM products ORDER BY category, product;

-- 5
SELECT MIN(business_date), MAX(business_date), COUNT(DISTINCT branch) FROM orders;

-- 6
WITH o AS (SELECT order_id, BOOL_OR(product='دوربین ورزشی') AS b FROM order_items GROUP BY order_id), t AS (SELECT b, COUNT(*) n FROM o GROUP BY b), x AS (SELECT DISTINCT order_id, product FROM order_items WHERE product<>'دوربین ورزشی') SELECT x.product, COUNT(*) FILTER (WHERE o.b) AS with_camera, ROUND(100.0*COUNT(*) FILTER (WHERE o.b)/(SELECT n FROM t WHERE b),1) AS pct_camera, ROUND(100.0*COUNT(*) FILTER (WHERE NOT o.b)/(SELECT n FROM t WHERE NOT b),1) AS pct_other, (SELECT n FROM t WHERE b) AS camera_orders, (SELECT n FROM t WHERE NOT b) AS other_orders FROM x JOIN o USING(order_id) GROUP BY x.product ORDER BY with_camera DESC;

-- 7
SELECT min(business_date), max(business_date), count(*), count(DISTINCT business_date), count(DISTINCT branch) FROM orders;

-- 8
SELECT date_trunc('month',business_date)::date m, count(DISTINCT business_date) days, count(*) FILTER (WHERE status='COMPLETED') closed, count(*) FILTER (WHERE status='CANCELLED') canc, sum(net) FILTER (WHERE status='COMPLETED') net, sum(gross) FILTER (WHERE status='COMPLETED') gross, sum(discount) FILTER (WHERE status='COMPLETED') disc FROM orders GROUP BY 1 ORDER BY 1;

-- 9
SELECT business_date<'2026-11-01' AS oct, round(sum(net)/count(DISTINCT business_date),0) per_day, round(sum(net),0) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-01' AND '2026-11-30' GROUP BY 1;

-- 10
SELECT date_trunc('month',business_date)::date m, sum(net) net, sum(cost) cost, sum(net)-sum(cost) margin, round(100*(sum(net)-sum(cost))/sum(net),1) pct, count(*) FILTER (WHERE cost IS NULL) nullcost FROM order_items WHERE (business_date BETWEEN '2026-12-01' AND '2026-12-21') OR (business_date BETWEEN '2026-11-01' AND '2026-11-21') GROUP BY 1 ORDER BY 1;

-- 11
SELECT round(100*(sum(net-cost) FILTER (WHERE business_date>='2026-12-01') / sum(net-cost) FILTER (WHERE business_date<='2026-11-21') - 1),1) FROM order_items WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21' OR business_date BETWEEN '2026-11-01' AND '2026-11-21';

-- 12
SELECT round(sum(net)/count(DISTINCT business_date),0) avg_day, count(DISTINCT business_date) d, sum(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 13
SELECT round(sum(net)/count(*),0) aov, count(*) n, sum(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 14
SELECT CASE WHEN business_date>='2026-12-01' THEN 'dec' ELSE 'nov' END p, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),2) pct FROM orders WHERE (business_date BETWEEN '2026-12-01' AND '2026-12-21') OR (business_date BETWEEN '2026-11-01' AND '2026-11-21') GROUP BY 1;

-- 15
SELECT round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),2) pct, count(*) FILTER (WHERE status='CANCELLED') c, count(*) t FROM orders WHERE business_date BETWEEN '2026-07-01' AND '2026-10-31';

-- 16
SELECT round(sum(net)/count(DISTINCT customer_id),0) per_customer, count(DISTINCT customer_id) g, sum(net) s, count(*) n, count(*) FILTER (WHERE customer_id IS NULL) zero FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 17
SELECT CASE WHEN business_date>='2026-12-01' THEN 'dec' ELSE 'nov' END p, sum(discount) d, sum(gross) g, round(100*sum(discount)/sum(gross),2) pct, round(100.0*count(*) FILTER (WHERE discount>0)/count(*),1) share_orders FROM orders WHERE status='COMPLETED' AND ((business_date BETWEEN '2026-12-01' AND '2026-12-21') OR (business_date BETWEEN '2026-11-01' AND '2026-11-21')) GROUP BY 1;

-- 18
SELECT round(100*sum(discount)/sum(gross),2) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-07-01' AND '2026-10-31';

-- 19
SELECT sum(net) net, sum(tax) tax, sum(shipping) shipping, sum(net+tax+shipping) total FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 20
SELECT method, sum(amount) a FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21' GROUP BY method UNION ALL SELECT 'TOTAL', sum(amount) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 21
SELECT count(*), sum(amount) a FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 22
SELECT (SELECT sum(amount) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21') - (SELECT sum(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21');

-- 23
SELECT p.product, p.category, p.active, MAX(i.business_date) AS last_sold, COALESCE(SUM(i.quantity) FILTER (WHERE i.business_date >= DATE '2026-11-22'),0) AS q30, COALESCE(SUM(i.quantity) FILTER (WHERE i.business_date >= DATE '2026-10-23' AND i.business_date < DATE '2026-11-22'),0) AS q_prev30, COALESCE(SUM(i.quantity),0) AS q_all, MIN(i.business_date) first_sold FROM products p LEFT JOIN order_items i ON i.product=p.product GROUP BY p.product, p.category, p.active ORDER BY q30;

-- 24
SELECT branch, MIN(business_date) first_sold, MAX(business_date) last_sold, SUM(quantity) q, SUM(quantity) FILTER (WHERE business_date BETWEEN DATE '2026-10-12' AND DATE '2026-11-10') q_last30, SUM(net) FILTER (WHERE business_date BETWEEN DATE '2026-10-12' AND DATE '2026-11-10') s_last30, SUM(net-cost) FILTER (WHERE business_date BETWEEN DATE '2026-10-12' AND DATE '2026-11-10') m_last30 FROM order_items WHERE product='مبدل برق' GROUP BY branch;

-- 25
SELECT SUM(quantity) q, SUM(net) s, SUM(net-cost) m, DATE '2026-12-21' - DATE '2026-11-10' days_without FROM order_items WHERE product='مبدل برق' AND business_date BETWEEN DATE '2026-10-12' AND DATE '2026-11-10';

-- 26
SELECT product, category, SUM(quantity) qty, SUM(net) sales, SUM(net)-SUM(cost) margin, ROUND((SUM(net)-SUM(cost))/SUM(quantity),1) margin_per_unit, ROUND(100*(SUM(net)-SUM(cost))/SUM(net),1) margin_pct, ROUND(100.0*(SUM(net)-SUM(cost))/SUM(SUM(net)-SUM(cost)) OVER (),1) share_margin, ROUND(100.0*SUM(net)/SUM(SUM(net)) OVER (),1) share_sales FROM order_items WHERE business_date BETWEEN DATE '2026-09-23' AND DATE '2026-12-21' GROUP BY product, category ORDER BY qty DESC;

-- 27
SELECT product, price, unit_cost, price-unit_cost AS list_margin, ROUND(100*(price-unit_cost)/price,1) pct FROM products WHERE category='دستگاه‌ها';

-- 28
SELECT ROUND(100*(SUM(net)-SUM(cost))/SUM(net),1) pct_all, ROUND(SUM(net-cost)/SUM(quantity),1) per_unit_all, ROUND(SUM(quantity)/17.0) avg_qty_per_product FROM order_items WHERE business_date BETWEEN DATE '2026-09-23' AND DATE '2026-12-21';

-- 29
SELECT to_char(business_date,'YYYY-MM') m, product, ROUND(SUM(net)/SUM(quantity),1) net_unit, ROUND(SUM(cost)/SUM(quantity),1) cost_unit, ROUND(100*SUM(net-cost)/SUM(net),1) pct FROM order_items WHERE product IN ('دوربین ورزشی','لپ‌تاپ') GROUP BY 1,2 ORDER BY 2,1;

-- 30
SELECT date_trunc('week',business_date)::date wk, COUNT(DISTINCT business_date) days, COUNT(*) orders, SUM(net) sales, ROUND(AVG(net),1) aov FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-10-05' GROUP BY 1 ORDER BY 1;

-- 31
SELECT weekday, COUNT(DISTINCT business_date) days, ROUND(SUM(net)/COUNT(DISTINCT business_date)) avg_sales, ROUND(MIN(d)) mn, ROUND(MAX(d)) mx FROM (SELECT business_date, weekday, SUM(net) net, SUM(SUM(net)) OVER (PARTITION BY business_date) d FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-11-23' AND DATE '2026-12-20' GROUP BY business_date, weekday) x GROUP BY weekday ORDER BY weekday;

-- 32
SELECT business_date, weekday, COUNT(*) orders, SUM(net) sales FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-12-07' GROUP BY 1,2 ORDER BY 1;

-- 33
SELECT (business_date - (weekday-1))::date wk, branch, COUNT(DISTINCT business_date) days, COUNT(*) orders, SUM(net) sales, ROUND(AVG(net),1) aov FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-10-26' GROUP BY 1,2 ORDER BY 2,1;

-- 34
SELECT (business_date - (weekday-1))::date wk, COUNT(DISTINCT business_date) days, COUNT(*) orders, SUM(net) sales FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-10-26' GROUP BY 1 ORDER BY 1;

-- 35
WITH d AS (SELECT branch, business_date, weekday, SUM(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-26' AND DATE '2026-12-21' AND NOT (branch='شمال' AND business_date BETWEEN DATE '2026-12-16' AND DATE '2026-12-20') GROUP BY 1,2,3), r AS (SELECT *, ROW_NUMBER() OVER (PARTITION BY branch, weekday ORDER BY business_date DESC) rn FROM d), a AS (SELECT branch, weekday, AVG(s) av, MIN(s) mn, MAX(s) mx FROM r WHERE rn<=6 GROUP BY 1,2), t AS (SELECT weekday, SUM(av) f, SUM(mn) lo, SUM(mx) hi FROM a GROUP BY 1) SELECT weekday, ROUND(f) f, ROUND(SUM(f) OVER ()) week_total, ROUND(SUM(f) FILTER (WHERE TRUE) OVER ()/7) per_day FROM t ORDER BY weekday;

-- 36
WITH d AS (SELECT branch, business_date, weekday, SUM(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-26' AND DATE '2026-12-21' AND NOT (branch='شمال' AND business_date BETWEEN DATE '2026-12-16' AND DATE '2026-12-20') GROUP BY 1,2,3), r AS (SELECT *, ROW_NUMBER() OVER (PARTITION BY branch, weekday ORDER BY business_date DESC) rn FROM d) SELECT branch, ROUND(SUM(av)) wk FROM (SELECT branch, weekday, AVG(s) av FROM r WHERE rn<=6 GROUP BY 1,2) x GROUP BY branch;

-- 37
SELECT MIN(s), MAX(s), ROUND(AVG(s)) FROM (SELECT (business_date - (weekday-1))::date wk, SUM(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-26' AND DATE '2026-12-13' GROUP BY 1) x;

-- 38
SELECT business_date, COUNT(*) orders, SUM(net) sales, MIN(hour_of_day) mn, MAX(hour_of_day) mx FROM orders WHERE branch='شمال' AND status='COMPLETED' AND business_date BETWEEN DATE '2026-12-14' AND DATE '2026-12-21' GROUP BY 1 ORDER BY 1;

-- 39
SELECT business_date, weekday, COUNT(*) FILTER (WHERE status='COMPLETED') closed, COUNT(*) FILTER (WHERE status='CANCELLED') cancelled, SUM(net) FILTER (WHERE status='COMPLETED') sales, COUNT(*) FILTER (WHERE channel='IN_STORE' AND status='COMPLETED') in_store, COUNT(*) FILTER (WHERE channel='WEB' AND status='COMPLETED') take, COUNT(*) FILTER (WHERE channel='APP' AND status='COMPLETED') deliv, MIN(hour_of_day), MAX(hour_of_day) FROM orders WHERE branch='شمال' AND business_date >= DATE '2026-12-01' GROUP BY 1,2 ORDER BY 1;

-- 40
SELECT CASE WHEN business_date >= DATE '2026-12-14' THEN 'after' ELSE 'before' END p, channel, COUNT(*) orders, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) per_day, ROUND(AVG(net),1) aov, ROUND(SUM(net)/COUNT(DISTINCT business_date)) sales_day, ROUND(AVG(fulfilment_minutes)) mins FROM orders WHERE branch='شمال' AND status='COMPLETED' AND business_date >= DATE '2026-11-16' GROUP BY 1,2 ORDER BY 2,1;

-- 41
SELECT CASE WHEN business_date >= DATE '2026-12-14' THEN 'after' ELSE 'before' END p, hour_of_day, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) per_day, ROUND(AVG(fulfilment_minutes)) mins FROM orders WHERE branch='شمال' AND status='COMPLETED' AND business_date >= DATE '2026-11-16' GROUP BY 1,2 ORDER BY 2,1;

-- 42
WITH d AS (SELECT business_date, weekday, SUM(net) s, COALESCE(SUM(net) FILTER (WHERE hour_of_day>=18 OR hour_of_day<=1),0) eve FROM orders WHERE branch='شمال' AND status='COMPLETED' GROUP BY 1,2), b AS (SELECT weekday, AVG(s) s, AVG(eve) eve FROM d WHERE business_date BETWEEN DATE '2026-11-18' AND DATE '2026-12-15' GROUP BY 1) SELECT ROUND(SUM(b.s)) expected, SUM(d.s) actual, ROUND(SUM(b.s)-SUM(d.s)) lost, ROUND(SUM(b.eve)) usual_evening, SUM(d.eve) actual_evening FROM d JOIN b USING(weekday) WHERE d.business_date BETWEEN DATE '2026-12-16' AND DATE '2026-12-20';

-- 43
SELECT branch, status, channel, COUNT(*) n, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) per_day, ROUND(AVG(net),1) aov, ROUND(100*SUM(discount)/NULLIF(SUM(gross),0),1) disc_pct, ROUND(count(customer_id),1) guests, ROUND(AVG(fulfilment_minutes)) mins FROM orders WHERE business_date BETWEEN DATE '2026-09-15' AND DATE '2026-12-15' GROUP BY 1,2,3 ORDER BY 2,3,1;

-- 44
WITH n AS (SELECT branch, COUNT(*) orders FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-09-15' AND DATE '2026-12-15' GROUP BY 1) SELECT i.category, i.branch, ROUND(100.0*COUNT(DISTINCT i.order_id)/n.orders,1) pct_orders, ROUND(SUM(i.net)/n.orders,1) net_per_order FROM order_items i JOIN n USING(branch) WHERE business_date BETWEEN DATE '2026-09-15' AND DATE '2026-12-15' GROUP BY i.category, i.branch, n.orders ORDER BY 1,2;

-- 45
SELECT branch, to_char(business_date,'YYYY-MM') m, ROUND(SUM(net)/COUNT(DISTINCT business_date)) sales_day, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) orders_day, ROUND(AVG(net),1) aov FROM orders WHERE status='COMPLETED' AND NOT (branch='شمال' AND business_date BETWEEN DATE '2026-12-16' AND DATE '2026-12-20') GROUP BY 1,2 ORDER BY 1,2;

-- 46
SELECT branch, reason, COUNT(*) n, SUM(amount) a FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date >= DATE '2026-09-15' GROUP BY 1,2 ORDER BY 1,4 DESC;

-- 47
WITH x AS (SELECT branch, CASE WHEN hour_of_day BETWEEN 2 AND 11 THEN 'a-morning' WHEN hour_of_day BETWEEN 12 AND 15 THEN 'b-midday' WHEN hour_of_day BETWEEN 16 AND 18 THEN 'c-afternoon' ELSE 'd-evening' END part, COUNT(*)::numeric/COUNT(DISTINCT business_date) od FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-09-15' AND DATE '2026-12-15' GROUP BY 1,2) SELECT part, ROUND(MAX(od) FILTER (WHERE branch='شمال'),1) north, ROUND(MAX(od) FILTER (WHERE branch='مرکزی'),1) central, ROUND(100*MAX(od) FILTER (WHERE branch='شمال')/MAX(od) FILTER (WHERE branch='مرکزی')) pct FROM x GROUP BY part ORDER BY part;

-- 48
SELECT branch, COUNT(*) n, ROUND(AVG(fulfilment_minutes),1) avg_min, percentile_cont(0.5) WITHIN GROUP (ORDER BY fulfilment_minutes) med, percentile_cont(0.9) WITHIN GROUP (ORDER BY fulfilment_minutes) p90, ROUND(count(customer_id),2) guests, ROUND(AVG(net),1) aov FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date >= DATE '2026-09-23' GROUP BY 1;

-- 49
SELECT branch, to_char(business_date,'YYYY-MM') m, ROUND(AVG(fulfilment_minutes),1) avg_min FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' GROUP BY 1,2 ORDER BY 1,2;

-- 50
SELECT branch, CASE WHEN hour_of_day BETWEEN 2 AND 11 THEN 'a-morning' WHEN hour_of_day BETWEEN 12 AND 15 THEN 'b-midday' WHEN hour_of_day BETWEEN 16 AND 18 THEN 'c-afternoon' ELSE 'd-evening' END part, ROUND(AVG(fulfilment_minutes)) m, COUNT(*) n FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date >= DATE '2026-09-23' GROUP BY 1,2 ORDER BY 2,1;

-- 51
SELECT ROUND(AVG(fulfilment_minutes) FILTER (WHERE branch='شمال') - AVG(fulfilment_minutes) FILTER (WHERE branch='مرکزی')) diff FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date >= DATE '2026-09-23';

-- 52
SELECT branch, product, SUM(quantity) q, ROUND(SUM(quantity)/7.0,1) per_day FROM order_items WHERE business_date BETWEEN DATE '2026-12-15' AND DATE '2026-12-21' AND product IN ('ماوس بی‌سیم','کیبورد','قاب گوشی') GROUP BY 1,2 ORDER BY 1,2;

-- 53
SELECT product, SUM(quantity) q, ROUND(SUM(quantity)/28.0,1) per_day FROM order_items WHERE business_date BETWEEN DATE '2026-11-24' AND DATE '2026-12-21' AND product IN ('ماوس بی‌سیم','کیبورد','قاب گوشی') GROUP BY 1 ORDER BY 1;

-- 54
SELECT branch, CASE WHEN hour_of_day BETWEEN 2 AND 11 THEN 'a-morning' WHEN hour_of_day BETWEEN 12 AND 15 THEN 'b-midday' WHEN hour_of_day BETWEEN 16 AND 18 THEN 'c-17' ELSE 'd-evening' END part, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) orders_day, ROUND(COUNT(DISTINCT (business_date::text||employee))::numeric/COUNT(DISTINCT business_date),1) employees_day, ROUND(COUNT(*)::numeric/COUNT(DISTINCT (business_date::text||employee)),1) orders_per_emp FROM orders WHERE business_date BETWEEN DATE '2026-11-18' AND DATE '2026-12-15' GROUP BY 1,2 ORDER BY 1,2;

-- 55
WITH d AS (SELECT branch, business_date, COUNT(*) o, COUNT(DISTINCT employee) e, SUM(net) FILTER (WHERE status='COMPLETED') s FROM orders WHERE (hour_of_day>=17 OR hour_of_day<=1) AND business_date BETWEEN DATE '2026-11-18' AND DATE '2026-12-15' GROUP BY 1,2) SELECT branch, ROUND(AVG(o),1) orders_eve, ROUND(AVG(e),1) emp, ROUND(AVG(o::numeric/e),1) per_emp, MIN(o) mn, MAX(o) mx FROM d GROUP BY branch;

-- 56
SELECT branch, weekday, ROUND(COUNT(*)::numeric/COUNT(DISTINCT business_date),1) orders_eve FROM orders WHERE (hour_of_day>=17 OR hour_of_day<=1) AND business_date BETWEEN DATE '2026-11-18' AND DATE '2026-12-15' GROUP BY 1,2 ORDER BY 1,2;

-- 57
SELECT branch, hour_of_day, ROUND(COUNT(*)::numeric/28,1) per_day FROM orders WHERE business_date BETWEEN DATE '2026-11-18' AND DATE '2026-12-15' AND (hour_of_day>=17 OR hour_of_day<=1) GROUP BY 1,2 ORDER BY 1, (hour_of_day+22)%24;

-- 58
SELECT DISTINCT branch FROM orders;

-- 59
SELECT DISTINCT product FROM products WHERE product LIKE '%فروشگاه%';

-- 60
SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN DATE '2026-12-01' AND DATE '2026-12-21';

-- 61
SELECT SUM(net) sales, COUNT(*) orders FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-11-01' AND DATE '2026-11-21';

-- 62
SELECT branch, COUNT(*) orders, SUM(net) sales FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-12-01' AND DATE '2026-12-21' GROUP BY branch;

-- 63
SELECT COUNT(*) orders, SUM(net) sales, ROUND(AVG(net),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-12-01' AND DATE '2026-12-21';

-- 64
SELECT ROUND(100.0*(a.s-b.s)/b.s,1) pct, b.s - a.s diff FROM (SELECT SUM(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-12-01' AND DATE '2026-12-21') a, (SELECT SUM(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-11-01' AND DATE '2026-11-21') b;

-- 65
SELECT branch, SUM(net) FILTER (WHERE business_date BETWEEN DATE '2026-12-01' AND DATE '2026-12-21') dec_s, SUM(net) FILTER (WHERE business_date BETWEEN DATE '2026-11-01' AND DATE '2026-11-21') nov_s FROM orders WHERE status='COMPLETED' GROUP BY branch;

-- 66
SELECT product, category, sum(quantity) qty, sum(net) net, sum(net)-sum(cost) margin, round(100*sum(net)/sum(sum(net)) OVER (),1) share, min(business_date), max(business_date) FROM order_items WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21' GROUP BY 1,2 ORDER BY net DESC;

-- 67
SELECT min(business_date), max(business_date), SUM(net) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-30') AS nov, COUNT(*) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-30') AS n, SUM(net) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-01' AND '2026-10-31') AS oct, MIN(business_date) FILTER (WHERE business_date>='2026-12-21') FROM orders;

-- 68
SELECT ROUND(100*(SUM(net) FILTER (WHERE business_date>='2026-11-01')/SUM(net) FILTER (WHERE business_date<'2026-11-01')-1),1) total_chg, ROUND(SUM(net) FILTER (WHERE business_date>='2026-11-01')/30,0) nd, ROUND(SUM(net) FILTER (WHERE business_date<'2026-11-01')/31,0) od, ROUND(100*((SUM(net) FILTER (WHERE business_date>='2026-11-01')/30)/(SUM(net) FILTER (WHERE business_date<'2026-11-01')/31)-1),1) day_chg FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-01' AND '2026-11-30';

-- 69
SELECT SUM(net) s, SUM(cost) c, SUM(net)-SUM(cost) m, ROUND(100*(SUM(net)-SUM(cost))/SUM(net),1) p, COUNT(*) FILTER (WHERE cost IS NULL) nulls, MAX(business_date) FROM order_items WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 70
SELECT business_date, COUNT(*), SUM(net) FROM orders WHERE status='COMPLETED' AND business_date>='2026-12-18' GROUP BY 1 ORDER BY 1;

-- 71
SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 72
SELECT COUNT(DISTINCT business_date) d, SUM(net) s, ROUND(SUM(net)/COUNT(DISTINCT business_date),0) a, MIN(business_date), MAX(business_date) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 73
SELECT SUM(net) s, COUNT(*) n, ROUND(SUM(net)/COUNT(*),1) a FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 74
SELECT channel, COUNT(*) n, ROUND(SUM(net)/COUNT(*),1) a FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21' GROUP BY 1;

-- 75
SELECT COUNT(*) t, COUNT(*) FILTER (WHERE status='CANCELLED') c, ROUND(100.0*COUNT(*) FILTER (WHERE status='CANCELLED')/COUNT(*),1) r FROM orders WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 76
SELECT COUNT(*) t, COUNT(*) FILTER (WHERE status='CANCELLED') c, ROUND(100.0*COUNT(*) FILTER (WHERE status='CANCELLED')/COUNT(*),1) r FROM orders WHERE business_date BETWEEN '2026-11-01' AND '2026-11-30';

-- 77
SELECT SUM(net) s, count(DISTINCT customer_id) g, ROUND(SUM(net)/NULLIF(count(DISTINCT customer_id),0),1) a, COUNT(*) FILTER (WHERE customer_id IS NULL) z FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 78
SELECT SUM(gross) g, SUM(discount) d, ROUND(100*SUM(discount)/SUM(gross),1) p FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 79
SELECT ROUND(100*SUM(discount)/SUM(gross),1) p FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-21';

-- 80
SELECT method, SUM(amount), MIN(business_date), MAX(business_date), SUM(SUM(amount)) OVER () total FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22' GROUP BY 1;

-- 81
SELECT COALESCE(SUM(amount),0), COUNT(*) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22';

-- 82
SELECT SUM(net) net, SUM(tax) tax, SUM(shipping) shipping, SUM(net+tax+shipping) tot, SUM(net) FILTER (WHERE business_date='2026-12-22') today FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22';

-- 83
WITH t AS (SELECT sum(net) FILTER (WHERE business_date>='2026-12-14') l, sum(net) FILTER (WHERE business_date<'2026-12-14') p, count(*) FILTER (WHERE business_date>='2026-12-14') ln, count(*) FILTER (WHERE business_date<'2026-12-14') pn FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20') SELECT l,p,l-p d, round(100*(l-p)/p,1) pct, ln,pn, round(100.0*(ln-pn)/pn,1) npct, round(100*((l/ln)/(p/pn)-1),1) aovpct FROM t;

-- 84
SELECT branch, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l, round(100*(sum(net) FILTER (WHERE business_date>='2026-12-14')/sum(net) FILTER (WHERE business_date<'2026-12-14')-1),1) pct, count(*) FILTER (WHERE business_date<'2026-12-14') pn, count(*) FILTER (WHERE business_date>='2026-12-14') ln FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1;

-- 85
SELECT weekday, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l, sum(net) FILTER (WHERE business_date>='2026-12-14') - sum(net) FILTER (WHERE business_date<'2026-12-14') d FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 86
SELECT round(avg(w),0) avg4 FROM (SELECT business_date - (weekday-1) * INTERVAL '1' DAY wk, sum(net) w FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-16' AND '2026-12-13' GROUP BY 1) t;

-- 87
SELECT min(business_date), max(business_date), SUM(net) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-30') nov, COUNT(*) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-30') n, SUM(net) FILTER (WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-01' AND '2026-10-31') oct, COUNT(*) FILTER (WHERE business_date='2026-12-22') today_n FROM orders;

-- 88
SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-11-01' AND '2026-11-30';

-- 89
SELECT ROUND(100.0*(3572835.50-3597393.00)/3597393.00,1);

-- 90
SELECT SUM(net) sales, SUM(cost) cost, SUM(net)-SUM(cost) margin, ROUND(100.0*(SUM(net)-SUM(cost))/SUM(net),1) pct, COUNT(*) FILTER (WHERE cost IS NULL) nullcost, SUM(net) FILTER (WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21') s21 FROM order_items WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 91
SELECT (SELECT SUM(net)-SUM(cost) FROM order_items WHERE business_date BETWEEN '2026-11-01' AND '2026-11-21') nov_margin, (SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21') refunds_dec, (SELECT COUNT(*) FROM orders WHERE business_date='2026-12-22') today;

-- 92
SELECT ROUND(100.0*(1451021.0-1554654.0)/1554654.0,1) ch, (SELECT ROUND(100.0*(SUM(net)-SUM(cost))/SUM(net),1) FROM order_items WHERE business_date BETWEEN '2026-11-01' AND '2026-11-21') nov_pct;

-- 93
SELECT COUNT(DISTINCT business_date) days, SUM(net) sales, ROUND(SUM(net)/COUNT(DISTINCT business_date),0) avg_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 94
SELECT COUNT(DISTINCT business_date) days, ROUND(SUM(net)/COUNT(DISTINCT business_date),0) avg_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-22' AND '2026-12-21';

-- 95
SELECT COUNT(*) n, SUM(net) sales, ROUND(SUM(net)/COUNT(*),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21';

-- 96
SELECT channel, COUNT(*) n, ROUND(SUM(net)/COUNT(*),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-22' AND '2026-12-21' GROUP BY channel ORDER BY channel;

-- 97
SELECT COUNT(*) total, COUNT(*) FILTER (WHERE status='CANCELLED') c, ROUND(100.0*COUNT(*) FILTER (WHERE status='CANCELLED')/COUNT(*),1) pct FROM orders WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 98
SELECT ROUND(100.0*COUNT(*) FILTER (WHERE status='CANCELLED')/COUNT(*),1) nov_pct FROM orders WHERE business_date BETWEEN '2026-11-01' AND '2026-11-30';

-- 99
SELECT SUM(net) sales, count(DISTINCT customer_id) g, ROUND(SUM(net)/NULLIF(count(DISTINCT customer_id),0),1) per_customer, COUNT(*) n, COUNT(*) FILTER (WHERE customer_id IS NULL) zero FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 100
SELECT SUM(gross) gross, SUM(discount) d, SUM(net) net, ROUND(100.0*SUM(discount)/SUM(gross),1) pct, COUNT(*) FILTER (WHERE discount>0) nd, COUNT(*) n FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 101
SELECT ROUND(100.0*SUM(discount)/SUM(gross),1) nov_pct FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-30';

-- 102
SELECT (SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22') refunds, (SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22') - COALESCE((SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22'),0) after_ref, SUM(net) net, SUM(tax) tax, SUM(shipping) shipping, SUM(net+tax+shipping) total FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22';

-- 103
SELECT method, SUM(amount) s FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21' GROUP BY method ORDER BY s DESC;

-- 104
SELECT SUM(amount) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 105
SELECT date_trunc('week',business_date)::date wk, count(*) n, sum(net) net, round(sum(net)/count(*),1) aov, sum(discount) disc FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-26' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 106
SELECT branch, channel, count(*) FILTER (WHERE business_date<'2026-12-14') pn, count(*) FILTER (WHERE business_date>='2026-12-14') ln, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l, coalesce(sum(net) FILTER (WHERE business_date>='2026-12-14'),0)-coalesce(sum(net) FILTER (WHERE business_date<'2026-12-14'),0) d FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1,2 ORDER BY d;

-- 107
SELECT weekday, count(*) FILTER (WHERE business_date<'2026-12-14') pn, count(*) FILTER (WHERE business_date>='2026-12-14') ln, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 108
SELECT category, sum(quantity) FILTER (WHERE business_date<'2026-12-14') pq, sum(quantity) FILTER (WHERE business_date>='2026-12-14') lq, coalesce(sum(net) FILTER (WHERE business_date>='2026-12-14'),0)-coalesce(sum(net) FILTER (WHERE business_date<'2026-12-14'),0) d FROM order_items WHERE business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1 ORDER BY d;

-- 109
SELECT CAST(business_date - (weekday-1) * INTERVAL '1' DAY AS date) wk, branch, count(*) n, sum(net) net, round(sum(net)/count(*),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-26' AND '2026-12-20' GROUP BY 1,2 ORDER BY 2,1;

-- 110
SELECT branch, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l, sum(net) FILTER (WHERE business_date>='2026-12-14')-sum(net) FILTER (WHERE business_date<'2026-12-14') d, count(*) FILTER (WHERE business_date<'2026-12-14') pn, count(*) FILTER (WHERE business_date>='2026-12-14') ln FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1;

-- 111
SELECT business_date, weekday, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') net, count(*) FILTER (WHERE status='CANCELLED') c, min(hour_of_day) FILTER (WHERE hour_of_day>1) fh, max(hour_of_day) lh FROM orders WHERE branch='شمال' AND business_date BETWEEN '2026-12-07' AND '2026-12-21' GROUP BY 1,2 ORDER BY 1;

-- 112
SELECT hour_of_day, count(*) FILTER (WHERE business_date<'2026-12-14') pn, count(*) FILTER (WHERE business_date>='2026-12-14') ln FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 113
SELECT branch, category, sum(quantity) FILTER (WHERE business_date<'2026-12-14') pq, sum(quantity) FILTER (WHERE business_date>='2026-12-14') lq FROM order_items WHERE business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1,2 ORDER BY 1,2;

-- 114
SELECT branch, product, sum(quantity) FILTER (WHERE business_date<'2026-12-14') pq, sum(quantity) FILTER (WHERE business_date>='2026-12-14') lq, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14') l FROM order_items WHERE business_date BETWEEN '2026-12-07' AND '2026-12-20' AND category IN ('دستگاه‌ها','محصولات صوتی') GROUP BY 1,2 ORDER BY 1,2;

-- 115
SELECT CASE WHEN business_date>='2026-12-14' THEN 'last' ELSE 'prev' END w, CASE WHEN hour_of_day BETWEEN 2 AND 17 THEN 'day' ELSE 'eve' END part, count(*) n, sum(net) net FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' AND weekday>=3 GROUP BY 1,2 ORDER BY 2,1;

-- 116
SELECT sum(net) FILTER (WHERE business_date>='2026-12-14' AND (hour_of_day>=18 OR hour_of_day<2)) - sum(net) FILTER (WHERE business_date<'2026-12-14' AND (hour_of_day>=18 OR hour_of_day<2)) eve_d, sum(net) FILTER (WHERE business_date>='2026-12-14' AND hour_of_day BETWEEN 2 AND 17) - sum(net) FILTER (WHERE business_date<'2026-12-14' AND hour_of_day BETWEEN 2 AND 17) day_d FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' AND weekday>=3;

-- 117
SELECT business_date, branch, sum(quantity) q FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-12-07' AND '2026-12-21' GROUP BY 1,2 ORDER BY 2,1;

-- 118
SELECT CASE WHEN business_date>='2026-12-14' THEN 'last' ELSE 'prev' END w, sum(quantity) q, sum(net) net FROM order_items WHERE product='هدفون نویزگیر' AND branch='مرکزی' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1;

-- 119
SELECT sum(net) FILTER (WHERE business_date>='2026-12-14') - sum(net) FILTER (WHERE business_date<'2026-12-14') d FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-12-07' AND '2026-12-20';

-- 120
SELECT CAST(business_date - (weekday-1) * INTERVAL '1' DAY AS date) wk, sum(quantity) q FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-11-02' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 121
SELECT min(business_date), max(business_date), count(DISTINCT business_date), count(DISTINCT branch) FROM orders;

-- 122
SELECT business_date, max(weekday) wd, sum(net) sales, count(*) n FROM orders WHERE status='COMPLETED' AND business_date < DATE '2026-12-22' GROUP BY business_date ORDER BY sales DESC LIMIT 12;

-- 123
SELECT min(business_date), max(business_date), count(*), count(DISTINCT branch) FROM orders;

-- 124
SELECT business_date, weekday, order_id, branch, hour_of_day, channel, employee, customer_id, gross, discount, net FROM orders WHERE status='CANCELLED' AND business_date BETWEEN '2026-12-17' AND '2026-12-20' ORDER BY business_date, hour_of_day;

-- 125
SELECT CASE WHEN weekday IN (4,5) THEN 'thu-fri' ELSE 'sat-sun' END w, count(*), sum(gross), sum(net), count(*) FILTER (WHERE employee='رضا') FROM orders WHERE status='CANCELLED' AND business_date BETWEEN '2026-12-17' AND '2026-12-20' GROUP BY 1;

-- 126
SELECT count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) FROM orders WHERE business_date IN ('2026-12-17','2026-12-18');

-- 127
SELECT order_id, branch, business_date, channel, employee, customer_id, net, discount FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-12-01' ORDER BY net DESC LIMIT 10;

-- 128
SELECT count(*) AS closed, count(*) FILTER (WHERE shipping=0) AS no_fee, count(*) FILTER (WHERE shipping IS NULL) AS null_fee, round(100.0*count(*) FILTER (WHERE shipping=0)/count(*),1) pct FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-14' AND '2026-12-20';

-- 129
SELECT channel, count(*) closed, count(*) FILTER (WHERE shipping=0) no_fee FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-14' AND '2026-12-20' GROUP BY channel;

-- 130
SELECT count(*), count(*) FILTER (WHERE shipping=0), round(100.0*count(*) FILTER (WHERE shipping=0)/count(*),1) FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' AND business_date BETWEEN '2026-12-14' AND '2026-12-20';

-- 131
SELECT r.order_id, r.branch, r.business_date, r.method, r.amount, r.reason, o.channel, o.net, o.tax, o.shipping, o.business_date AS order_date FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS r LEFT JOIN orders o ON o.order_id=r.order_id WHERE r.business_date = DATE '2026-12-21' ORDER BY r.amount DESC;

-- 132
SELECT CASE WHEN business_date BETWEEN '2026-09-23' AND '2026-12-21' THEN 'autumn' ELSE 'winter' END s, status, count(*), min(business_date), max(business_date) FROM orders WHERE business_date>='2026-09-23' GROUP BY 1,2;

-- 133
SELECT status, count(*) FROM orders WHERE business_date>='2026-10-01' GROUP BY 1;

-- 134
SELECT employee, count(*) n, sum(shipping) shipping_fees, avg(shipping) avg_all, count(*) FILTER (WHERE shipping>0) with_fee, avg(shipping) FILTER (WHERE shipping>0) avg_with_fee, avg(net) aov, 100.0*sum(shipping)/sum(net) pct, min(business_date), max(business_date), count(DISTINCT branch), max(branch) FROM orders WHERE status='COMPLETED' GROUP BY employee ORDER BY avg_all DESC;

-- 135
SELECT channel, count(*) n, avg(shipping), count(*) FILTER (WHERE shipping>0) FROM orders WHERE status='COMPLETED' GROUP BY channel;

-- 136
SELECT employee, count(*) n, avg(shipping) a, count(*) FILTER (WHERE shipping>0) t FROM orders WHERE status='COMPLETED' AND channel='IN_STORE' GROUP BY employee ORDER BY 3 DESC;

-- 137
SELECT employee, avg(shipping) a, count(*) n FROM orders WHERE status='COMPLETED' AND business_date >= DATE '2026-12-01' GROUP BY employee ORDER BY a DESC;

-- 138
SELECT product, category, count(*) FROM order_items WHERE product LIKE '%هدفون نویزگیر%' OR product ILIKE '%headphones%' GROUP BY 1,2;

-- 139
SELECT weekday, count(*) days, sum(q) qty, round(avg(q),1) avg_q, min(q), max(q), round(sum(q)*100.0/sum(o),1) per100 FROM (SELECT i.business_date, i.weekday, sum(CASE WHEN product='هدفون نویزگیر' THEN quantity ELSE 0 END) q, count(DISTINCT order_id) o FROM order_items i WHERE weekday IN (2,3) AND business_date BETWEEN '2026-09-22' AND '2026-12-16' GROUP BY 1,2) t GROUP BY weekday;

-- 140
SELECT weekday, count(DISTINCT business_date), sum(quantity), round(sum(quantity)*1.0/count(DISTINCT business_date),1), sum(net), round(sum(net)/count(DISTINCT business_date),0) FROM order_items WHERE product='هدفون نویزگیر' AND weekday IN (2,3) GROUP BY weekday;

-- 141
SELECT d.business_date, d.weekday, d.branch FROM (SELECT DISTINCT business_date, weekday, branch FROM orders WHERE business_date>='2026-07-01') d LEFT JOIN (SELECT DISTINCT business_date, branch FROM order_items WHERE product='هدفون نویزگیر') c ON c.business_date=d.business_date AND c.branch=d.branch WHERE c.business_date IS NULL ORDER BY 1;

-- 142
SELECT category, sum(net) s, 100.0*sum(net)/sum(sum(net)) OVER () pct, min(business_date), max(business_date) FROM order_items GROUP BY category ORDER BY s DESC;

-- 143
SELECT product, category, price, active FROM products ORDER BY category, product;

-- 144
SELECT CASE WHEN product LIKE '%ساعت هوشمند%' THEN product ELSE 'other' END p, sum(net) s, sum(quantity) q, 100.0*sum(net)/sum(sum(net)) OVER () pct FROM order_items GROUP BY 1 ORDER BY s DESC;

-- 145
SELECT date_trunc('month', business_date) m, 100.0*sum(net) FILTER (WHERE product LIKE '%ساعت هوشمند%')/sum(net) pct FROM order_items GROUP BY 1 ORDER BY 1;

-- 146
SELECT sum(net) FILTER (WHERE product='ساعت هوشمند') pz, sum(net) tot, 100.0*sum(net) FILTER (WHERE product='ساعت هوشمند')/sum(net) FILTER (WHERE category='دستگاه‌ها') of_main FROM order_items;

-- 147
SELECT product, sum(net) s, 100.0*sum(net)/sum(sum(net)) OVER () pct FROM order_items GROUP BY product ORDER BY s DESC LIMIT 4;

-- 148
SELECT method, sum(amount), round(100*sum(amount)/sum(sum(amount)) OVER (),1), count(*), min(business_date), max(business_date) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments WHERE business_date >= '2026-09-23' GROUP BY method;

-- 149
SELECT method, sum(amount), round(100*sum(amount)/sum(sum(amount)) OVER (),1) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS payments GROUP BY method;

-- 150
SELECT method, sum(amount), count(*) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date >= '2026-09-23' GROUP BY method;

-- 151
SELECT weekday, count(DISTINCT business_date) days, sum(net) s, sum(net)/count(DISTINCT business_date) per_day, count(*) n, avg(net) aov FROM orders WHERE status='COMPLETED' AND business_date < DATE '2026-12-22' GROUP BY weekday ORDER BY per_day DESC;

-- 152
SELECT category, sum(net), round(100*sum(net)/sum(sum(net)) OVER (),1) sh, sum(net)-sum(cost) margin, round(100*(sum(net)-sum(cost))/sum(net),1) m FROM order_items WHERE business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1 ORDER BY 2 DESC;

-- 153
SELECT product, category, sum(quantity), sum(net), round(100*sum(net)/sum(sum(net)) OVER (),1) sh, sum(net)-sum(cost) margin, round(100*(sum(net)-sum(cost))/sum(net),1) m FROM order_items WHERE business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1,2 ORDER BY 4 DESC;

-- 154
SELECT weekday, count(DISTINCT business_date), round(sum(net)/count(DISTINCT business_date),0), round(1.0*count(*)/count(DISTINCT business_date),1), round(avg(net),1) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1 ORDER BY 1;

-- 155
SELECT hour_of_day, count(*), sum(net), round(100*sum(net)/sum(sum(net)) OVER (),1), round(avg(net),1) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1 ORDER BY 1;

-- 156
SELECT CASE WHEN business_date>='2026-09-23' THEN 'last90' ELSE 'prev' END p, category, round(sum(net)/count(DISTINCT business_date),0) FROM order_items GROUP BY 1,2 ORDER BY 2,1;

-- 157
SELECT round(100*sum(net) FILTER (WHERE product IN ('ساعت هوشمند','دوربین ورزشی','هدفون نویزگیر','لپ‌تاپ'))/sum(net),1), round(100*sum(net) FILTER (WHERE hour_of_day IN (12,13,14))/sum(net),1) midday, round(100*sum(net) FILTER (WHERE hour_of_day IN (19,20,21,22))/sum(net),1) dinner, round(100*sum(net) FILTER (WHERE branch='مرکزی')/sum(net),1) central, round(100*sum(net) FILTER (WHERE channel='IN_STORE')/sum(net),1) in_store, round(100*sum(net) FILTER (WHERE channel='APP')/sum(net),1) del FROM order_items WHERE business_date BETWEEN '2026-09-23' AND '2026-12-21';

-- 158
SELECT round(avg(s) FILTER (WHERE weekday IN (4,5)),0), round(avg(s) FILTER (WHERE weekday NOT IN (4,5)),0), round(100*(avg(s) FILTER (WHERE weekday IN (4,5))/avg(s) FILTER (WHERE weekday NOT IN (4,5))-1),0) FROM (SELECT business_date, weekday, sum(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1,2) t;

-- 159
SELECT date_trunc('month', business_date) m, count(DISTINCT business_date) days, sum(net) s, count(*) n FROM orders WHERE status='COMPLETED' AND business_date < DATE '2026-12-22' GROUP BY 1 ORDER BY 1;

-- 160
SELECT branch, date_trunc('month', business_date) m, sum(net) s, sum(net)/count(DISTINCT business_date) per_day FROM orders WHERE status='COMPLETED' AND business_date < DATE '2026-12-22' GROUP BY 1,2 ORDER BY 1,2;

-- 161
SELECT sum(net) s, sum(net)/91 per_day, sum(net)/91*31 jan31, sum(net)/91*28 d28, sum(net)/91*90 q, min(business_date), max(business_date), count(DISTINCT business_date) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-09-22' AND DATE '2026-12-21';

-- 162
SELECT sum(net)/91*31 jan_mar31, sum(net)/91*28 feb, sum(net)/91*90 q, 3456579.50/30*90, 3572835.50/30*90 nov, 3480024.50/31*90 aug FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-09-22' AND DATE '2026-12-21';

-- 163
SELECT business_date - (weekday - 1) wk, count(DISTINCT business_date) d, sum(net) s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-05' AND DATE '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 164
SELECT branch, business_date - (weekday - 1) wk, sum(net) s, count(*) n FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-11-23' AND DATE '2026-12-20' GROUP BY 1,2 ORDER BY 1,2;

-- 165
SELECT business_date, weekday, sum(net) s, count(*) n, min(hour_of_day) FILTER (WHERE hour_of_day>1) h1, max(hour_of_day) h2 FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date >= DATE '2026-12-07' GROUP BY 1,2 ORDER BY 1;

-- 166
SELECT count(DISTINCT business_date) d, sum(net)/count(DISTINCT business_date) pd, sum(net)/count(DISTINCT business_date)*31 m31, sum(net)/count(DISTINCT business_date)*28 m28, sum(net)/count(DISTINCT business_date)*90 q FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-09-22' AND DATE '2026-12-21' AND business_date NOT BETWEEN DATE '2026-12-16' AND DATE '2026-12-20';

-- 167
SELECT CASE WHEN discount>0 THEN 'disc' ELSE 'none' END d, count(*), round(avg(gross),1), round(avg(net),1), sum(discount), round(100*sum(discount)/NULLIF(sum(gross),0),1) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1;

-- 168
SELECT date_trunc('month',business_date) m, count(*) orders, count(*) FILTER (WHERE discount>0) disc_orders, sum(discount), sum(net), count(DISTINCT business_date) FROM orders WHERE status='COMPLETED' GROUP BY 1 ORDER BY 1;

-- 169
SELECT product, count(DISTINCT business_date), sum(quantity), sum(discount), sum(net), round(100*sum(discount)/sum(gross),1), round(100*(sum(net)-sum(cost))/sum(net),1) FROM order_items WHERE business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1 ORDER BY 4 DESC;

-- 170
SELECT channel, hour_of_day, count(*), count(*) FILTER (WHERE discount>0), sum(discount) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1,2 ORDER BY 1,2;

-- 171
SELECT employee, branch, count(*), count(*) FILTER (WHERE discount>0), sum(discount), round(100*sum(discount)/sum(gross),2) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1,2;

-- 172
SELECT * FROM products ORDER BY category, price;

-- 173
SELECT business_date, weekday, count(*), count(*) FILTER (WHERE discount>0) d, sum(discount), sum(net) FROM orders WHERE status='COMPLETED' AND business_date>='2026-11-27' GROUP BY 1,2 ORDER BY 1;

-- 174
SELECT CASE WHEN business_date>='2026-12-01' THEN 'dec' ELSE 'nov' END p, product, sum(quantity) q, sum(discount), round(100*sum(discount)/sum(gross),1), count(*) FILTER (WHERE discount>0), round(avg(discount/gross) FILTER (WHERE discount>0)*100,1) FROM order_items WHERE business_date>='2026-11-01' GROUP BY 1,2 ORDER BY 2,1;

-- 175
SELECT CASE WHEN product IN ('قاب گوشی','محافظ صفحه','کابل شارژ') THEN 'promo' WHEN category='لوازم رایانه' THEN 'hot' ELSE 'other' END g, CASE WHEN business_date BETWEEN '2026-12-01' AND '2026-12-07' THEN 'b_promo' WHEN business_date BETWEEN '2026-11-24' AND '2026-11-30' THEN 'a_before' ELSE 'c_after' END w, sum(quantity), sum(net), sum(net)-sum(cost) margin, sum(discount) FROM order_items WHERE business_date BETWEEN '2026-11-24' AND '2026-12-14' GROUP BY 1,2 ORDER BY 1,2;

-- 176
SELECT CASE WHEN business_date BETWEEN '2026-12-01' AND '2026-12-07' THEN 'b_promo' WHEN business_date BETWEEN '2026-11-24' AND '2026-11-30' THEN 'a_before' ELSE 'c_after' END w, count(*), sum(net), round(avg(net),1) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-24' AND '2026-12-14' GROUP BY 1 ORDER BY 1;

-- 177
SELECT round(100.0*(849-535)/535,1) qty, round(100.0*(64245-55943)/55943,1) margin, 64245-55943 md, round(100*((140-35)/(140*0.8-35.0)-1),0) be_mojito, round(100*((190-70)/(190*0.8-70.0)-1),0) be_mouse, round(100*((120-30)/(120*0.8-30.0)-1),0) be_lemon;

-- 178
SELECT hour_of_day, count(*) n, count(DISTINCT business_date) days, sum(net) s, sum(net)/25 per_fri, count(*)/25.0 n_per_fri FROM orders WHERE status='COMPLETED' AND weekday=5 AND business_date < DATE '2026-12-22' GROUP BY hour_of_day ORDER BY (hour_of_day+22)%24;

-- 179
SELECT branch, hour_of_day, count(*)/25.0 n, sum(net)/25 s FROM orders WHERE status='COMPLETED' AND weekday=5 AND hour_of_day IN (9,10,23,0,1) AND business_date < DATE '2026-12-22' GROUP BY 1,2 ORDER BY 1,2;

-- 180
SELECT hour_of_day, count(*)*1.0/count(DISTINCT business_date) n, sum(net)/count(DISTINCT business_date) s, count(DISTINCT business_date) d FROM orders WHERE status='COMPLETED' AND weekday<>5 AND hour_of_day IN (9,10,23,0,1) AND business_date < DATE '2026-12-22' GROUP BY 1 ORDER BY 1;

-- 181
SELECT hour_of_day, sum(net)-sum(cost) margin, (sum(net)-sum(cost))/25 per_fri, count(DISTINCT business_date) d FROM order_items WHERE weekday=5 AND hour_of_day IN (9,0,1) AND business_date BETWEEN DATE '2026-07-01' AND DATE '2026-12-21' GROUP BY 1;

-- 182
SELECT CASE WHEN business_date>='2026-09-23' THEN 'last90' ELSE 'prev' END p, count(DISTINCT business_date) days, count(*) orders, sum(net) sales, round(sum(net)/count(DISTINCT business_date),0) per_day, round(1.0*count(*)/count(DISTINCT business_date),1) ord_day, round(avg(net),1) aov, sum(discount), round(100*sum(discount)/sum(gross),2) FROM orders WHERE status='COMPLETED' GROUP BY 1;

-- 183
SELECT date_trunc('month',business_date) m, branch, count(DISTINCT business_date), count(*), sum(net), round(sum(net)/count(DISTINCT business_date),0) per_day, round(avg(net),1) aov, round(100*sum(discount)/sum(gross),2) FROM orders WHERE status='COMPLETED' GROUP BY 1,2 ORDER BY 1,2;

-- 184
SELECT branch, channel, count(*), sum(net), round(100*sum(net)/sum(sum(net)) OVER (),1) sh, round(avg(net),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1,2 ORDER BY 4 DESC;

-- 185
SELECT date_trunc('month',business_date) m, product, round(avg(unit_price),1) price, round(sum(cost)/sum(quantity),1) ucost, round(1.0*sum(quantity)/count(DISTINCT business_date),1) qd FROM order_items WHERE product IN ('لپ‌تاپ','ساعت هوشمند','دوربین ورزشی','هدفون نویزگیر') GROUP BY 1,2 ORDER BY 2,1;

-- 186
SELECT CASE WHEN business_date>='2026-12-01' THEN 'dec1-21' WHEN business_date>='2026-11-01' THEN 'nov' ELSE 'oct' END p, branch, channel, round(1.0*count(*)/count(DISTINCT business_date),1) ord_day, round(avg(net),1) aov, round(sum(net)/count(DISTINCT business_date),0) FROM orders WHERE status='COMPLETED' AND business_date>='2026-10-01' GROUP BY 1,2,3 ORDER BY 2,3,1;

-- 187
SELECT business_date - (weekday-1) wk, branch, count(DISTINCT business_date), count(*), sum(net), round(avg(net),1) FROM orders WHERE status='COMPLETED' AND business_date>='2026-11-02' GROUP BY 1,2 ORDER BY 2,1;

-- 188
SELECT CASE WHEN business_date>='2026-12-01' THEN 'dec' WHEN business_date>='2026-11-01' THEN 'nov' ELSE 'oct' END p, branch, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),2) FROM orders WHERE business_date>='2026-10-01' GROUP BY 1,2 ORDER BY 2,1;

-- 189
SELECT reason, count(*), sum(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-09-23' AND '2026-12-21' GROUP BY 1 ORDER BY 3 DESC;

-- 190
SELECT business_date, weekday, count(*), sum(net), count(*) FILTER (WHERE channel='IN_STORE') din, count(*) FILTER (WHERE channel='APP') del, min(hour_of_day) FILTER (WHERE hour_of_day>1), max(hour_of_day) FROM orders WHERE branch='شمال' AND status='COMPLETED' AND business_date>='2026-12-01' GROUP BY 1,2 ORDER BY 1;

-- 191
SELECT employee, CASE WHEN business_date>='2026-11-01' THEN 'nov-dec' ELSE 'before' END p, count(*), count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),2), sum(net) FILTER (WHERE status='CANCELLED') FROM orders WHERE branch='مرکزی' GROUP BY 1,2 ORDER BY 1,2;

-- 192
SELECT date_trunc('month',business_date) m, count(*), sum(amount), count(*) FILTER (WHERE reason='کیفیت') FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds GROUP BY 1 ORDER BY 1;

-- 193
SELECT CASE WHEN business_date BETWEEN '2026-12-16' AND '2026-12-20' THEN 'short' ELSE 'normal' END p, count(DISTINCT business_date), round(1.0*count(*)/count(DISTINCT business_date),1), round(sum(net)/count(DISTINCT business_date),0), round(5*(sum(net)/count(DISTINCT business_date)),0) five FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-02' AND '2026-12-20' AND (business_date>='2026-12-16' OR business_date<='2026-12-13') GROUP BY 1;

-- 194
SELECT sum(net), count(*) FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-16' AND '2026-12-20';

-- 195
SELECT sum(net), count(*) FROM orders WHERE status='COMPLETED' AND branch='شمال' AND business_date BETWEEN '2026-12-09' AND '2026-12-13';

-- 196
SELECT CASE WHEN business_date>='2026-09-23' THEN 'last' ELSE 'prev' END p, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),2), count(*) FILTER (WHERE status='CANCELLED'), sum(net) FILTER (WHERE status='CANCELLED') FROM orders GROUP BY 1;

-- 197
SELECT round(100*((10489748.0/90)/(9481697.5/84)-1),1) growth, 243773.50-96148.00 lost, 314794.50 x;

-- 198
SELECT CASE WHEN business_date BETWEEN '2026-12-17' AND '2026-12-20' THEN 'missing' ELSE 'prior' END p, round(sum(quantity)/4.0,0), round(sum(net),0) FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-12-10' AND '2026-12-13' GROUP BY 1;

-- 199
SELECT CASE WHEN business_date<='2026-09-22' THEN '1summer' WHEN business_date<='2026-11-30' THEN '2autumn' ELSE '3dec' END p, round(100*sum(net) FILTER (WHERE channel<>'IN_STORE')/sum(net),1) off_share, round(sum(net) FILTER (WHERE channel<>'IN_STORE')/count(DISTINCT business_date),0) off_per_day, round(sum(net)/count(DISTINCT business_date),0) all_per_day FROM orders WHERE status='COMPLETED' AND business_date<='2026-12-21' GROUP BY 1 ORDER BY 1;

-- 200
SELECT p, channel, n, net, round(100*net/sum(net) OVER (PARTITION BY p),1) share, round(net/days,0) per_day FROM (SELECT CASE WHEN business_date<='2026-09-22' THEN '1summer' WHEN business_date<='2026-11-30' THEN '2autumn' ELSE '3dec' END p, channel, count(*) n, sum(net) net, count(DISTINCT business_date) days FROM orders WHERE status='COMPLETED' AND business_date<='2026-12-21' GROUP BY 1,2) t ORDER BY 1,2;

-- 201
SELECT date_trunc('month',business_date) m, round(100*sum(net) FILTER (WHERE channel='APP')/sum(net),1) del, round(100*sum(net) FILTER (WHERE channel='WEB')/sum(net),1) tk, round(100*sum(net) FILTER (WHERE channel<>'IN_STORE')/sum(net),1) off, round(sum(net) FILTER (WHERE channel='IN_STORE')/count(DISTINCT business_date),0) store_day FROM orders WHERE status='COMPLETED' AND business_date<='2026-12-21' GROUP BY 1 ORDER BY 1;

-- 202
SELECT min(business_date), max(business_date), count(*) FILTER (WHERE status='COMPLETED') closed, count(*) total, count(DISTINCT business_date) days, round(count(*) FILTER (WHERE status='COMPLETED')::numeric/count(DISTINCT business_date),1) per_day FROM orders WHERE business_date<='2026-12-21';

-- 203
SELECT weekday, count(DISTINCT business_date) days, round(count(*)::numeric/count(DISTINCT business_date),1) per_day, round(sum(net)/count(DISTINCT business_date),0) net_per_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-28' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 204
SELECT count(*) n, count(DISTINCT business_date) days, round(count(*)::numeric/count(DISTINCT business_date),1) per_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-28' AND '2026-12-20';

-- 205
SELECT date_trunc('month',business_date)::date m, count(DISTINCT business_date) days, round(count(*)::numeric/count(DISTINCT business_date),1) per_day, count(DISTINCT branch) FROM orders WHERE status='COMPLETED' AND business_date<='2026-12-21' GROUP BY 1 ORDER BY 1;

-- 206
SELECT branch, round(count(*)::numeric/84,1) per_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-28' AND '2026-12-20' GROUP BY 1;

-- 207
SELECT employee, branch, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct, sum(gross) FILTER (WHERE status='CANCELLED') cg, min(business_date), max(business_date) FROM orders GROUP BY 1,2 ORDER BY pct DESC;

-- 208
SELECT date_trunc('month',business_date)::date m, employee, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct FROM orders WHERE business_date>='2026-08-01' GROUP BY 1,2 ORDER BY 2,1;

-- 209
SELECT CAST(business_date - (weekday-1) * INTERVAL '1' DAY AS date) wk, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct FROM orders WHERE employee='رضا' AND business_date>='2026-10-19' GROUP BY 1 ORDER BY 1;

-- 210
SELECT CASE WHEN employee='رضا' THEN 'reza' ELSE 'others' END who, CASE WHEN hour_of_day>=18 OR hour_of_day<2 THEN 'eve' ELSE 'day' END part, channel, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct FROM orders WHERE business_date>='2026-11-01' AND branch='مرکزی' GROUP BY 1,2,3 ORDER BY 1,2,3;

-- 211
SELECT CASE WHEN business_date>='2026-11-01' THEN 'nov_dec' ELSE 'before' END p, CASE WHEN employee='رضا' THEN 'reza' ELSE 'others' END who, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct, sum(gross) FILTER (WHERE status='CANCELLED') cg, round(avg(gross) FILTER (WHERE status='CANCELLED'),0) avgc FROM orders GROUP BY 1,2 ORDER BY 1,2;

-- 212
SELECT hour_of_day, count(*) total, count(*) FILTER (WHERE status='CANCELLED') c, round(100.0*count(*) FILTER (WHERE status='CANCELLED')/count(*),1) pct FROM orders WHERE employee='رضا' AND business_date>='2026-11-01' GROUP BY 1 ORDER BY 1;

-- 213
SELECT o.status, o.employee='رضا' reza, count(DISTINCT o.order_id) orders, count(p.order_id) pays, sum(p.amount) amt FROM orders o JOIN (SELECT * FROM transactions WHERE type = 'PAYMENT') AS p ON p.order_id=o.order_id WHERE o.status='CANCELLED' GROUP BY 1,2;

-- 214
SELECT o.employee, count(*) n, sum(r.amount) amt FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS r JOIN orders o ON o.order_id=r.order_id WHERE r.business_date>='2026-11-01' GROUP BY 1 ORDER BY 1;

-- 215
SELECT round(CAST(1868.0*146/6983 AS numeric(12,3)),0) expected, round(CAST(194-1868.0*146/6983 AS numeric(12,3)),0) excess;

-- 216
SELECT product, price, unit_cost, category, active FROM products WHERE product ILIKE '%mouse%' OR product LIKE '%ماوس بی‌سیم%' OR category ILIKE '%coffee%' OR category LIKE '%رایانه%';

-- 217
SELECT product, unit_price, min(business_date), max(business_date), sum(quantity) FROM order_items WHERE product ILIKE '%mouse%' OR product LIKE '%ماوس بی‌سیم%' GROUP BY 1,2 ORDER BY 1,3;

-- 218
WITH o AS (SELECT CASE WHEN business_date<'2026-11-01' THEN '1before' ELSE '2after' END p, count(*) orders FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-09-11' AND '2026-12-21' GROUP BY 1), i AS (SELECT CASE WHEN business_date<'2026-11-01' THEN '1before' ELSE '2after' END p, product, sum(quantity) q, sum(net) net, sum(net)-sum(cost) margin FROM order_items WHERE business_date BETWEEN '2026-09-11' AND '2026-12-21' AND category IN ('لوازم رایانه','لوازم گوشی') GROUP BY 1,2) SELECT i.product, i.p, o.orders, i.q, round(100.0*i.q/o.orders,2) per100, i.net, i.margin FROM i JOIN o ON i.p=o.p ORDER BY 1,2;

-- 219
SELECT CASE WHEN business_date<'2026-11-01' THEN '1before' ELSE '2after' END p, count(DISTINCT business_date) days, sum(quantity) q, round(sum(quantity)::numeric/count(DISTINCT business_date),1) qd, round(sum(net)/count(DISTINCT business_date),0) netd, round((sum(net)-sum(cost))/count(DISTINCT business_date),0) md FROM order_items WHERE product='ماوس بی‌سیم' AND business_date BETWEEN '2026-09-11' AND '2026-12-21' GROUP BY 1 ORDER BY 1;

-- 220
SELECT round(100*(35.7/39.6-1),1) a, round(100*((1821.0/51)/(2020.0/51)-1),1) q, round(100*(325692.0/301350-1),1) net, round(100*(225537.0/190250-1),1) margin, round((225537-190250)/51.0,0) md_diff;

-- 221
SELECT CAST(business_date - (weekday-1) * INTERVAL '1' DAY AS date) wk, sum(quantity) FILTER (WHERE product='ماوس بی‌سیم') mouse, sum(quantity) FILTER (WHERE product='قاب گوشی') iced, sum(quantity) FILTER (WHERE product IN ('کیبورد','هاب')) other_hot FROM order_items WHERE business_date BETWEEN '2026-10-05' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 222
WITH o AS (SELECT count(*) n FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-12-21' AND business_date NOT BETWEEN '2026-12-01' AND '2026-12-07') SELECT product, sum(quantity) q, round(100.0*sum(quantity)/(SELECT n FROM o),2) per100 FROM order_items WHERE business_date BETWEEN '2026-11-01' AND '2026-12-21' AND business_date NOT BETWEEN '2026-12-01' AND '2026-12-07' AND product IN ('ماوس بی‌سیم','قاب گوشی') GROUP BY 1;

-- 223
SELECT DISTINCT category FROM products;

-- 224
SELECT date_trunc('week',business_date)::date wk, category, sum(quantity) q, sum(gross) gross, sum(discount) disc, sum(net) net, sum(net)-sum(cost) margin FROM order_items WHERE category ILIKE '%phone%' OR category ILIKE '%cold%' OR category LIKE '%سرد%' OR category LIKE '%لوازم%' GROUP BY 1,2 ORDER BY 2,1;

-- 225
SELECT business_date, sum(quantity) q, sum(gross) gross, sum(discount) disc, sum(net) net, sum(net)-sum(cost) margin, round(100*sum(discount)/sum(gross),1) dpct FROM order_items WHERE category='لوازم گوشی' AND business_date BETWEEN '2026-11-27' AND '2026-12-11' GROUP BY 1 ORDER BY 1;

-- 226
SELECT CASE WHEN business_date>='2026-12-01' THEN 'promo' ELSE 'base4w' END p, count(DISTINCT business_date) days, round(sum(quantity)/(count(DISTINCT business_date)/7.0),0) q_wk, round(sum(net)/(count(DISTINCT business_date)/7.0),0) net_wk, round(sum(net-cost)/(count(DISTINCT business_date)/7.0),0) m_wk, round(sum(discount)/(count(DISTINCT business_date)/7.0),0) disc_wk FROM order_items WHERE category='لوازم گوشی' AND business_date BETWEEN '2026-11-03' AND '2026-12-07' GROUP BY 1 ORDER BY 1;

-- 227
SELECT CASE WHEN business_date>='2026-12-01' THEN 'promo' ELSE 'base4w' END p, category, round(sum(quantity)/(count(DISTINCT business_date)/7.0),0) q_wk, round(sum(net-cost)/(count(DISTINCT business_date)/7.0),0) m_wk FROM order_items WHERE business_date BETWEEN '2026-11-03' AND '2026-12-07' GROUP BY 1,2 ORDER BY 2,1;

-- 228
SELECT CASE WHEN business_date>='2026-12-01' THEN 'promo' ELSE 'base4w' END p, round(count(*)/(count(DISTINCT business_date)/7.0),0) orders_wk, round(sum(net)/(count(DISTINCT business_date)/7.0),0) net_wk, round(sum(net)/count(*),1) aov FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-03' AND '2026-12-07' GROUP BY 1 ORDER BY 1;

-- 229
SELECT CASE WHEN business_date>='2026-12-01' THEN 'promo' ELSE 'base4w' END p, round(sum(net-cost)/(count(DISTINCT business_date)/7.0),0) total_margin_wk FROM order_items WHERE business_date BETWEEN '2026-11-03' AND '2026-12-07' GROUP BY 1 ORDER BY 1;

-- 230
SELECT round(CAST(100.0*(849-518)/518 AS numeric(10,3)),1) qpct, 64245-54432 md, 512765-514969 tot, 26430-528 extra_disc, 847640-841030 netd, round(CAST(100.0*(1245-1200)/1200 AS numeric(10,3)),1) opct;

-- 231
SELECT sum(discount) disc, sum(quantity) q, sum(net) net FROM order_items WHERE category='لوازم گوشی' AND business_date BETWEEN '2026-12-01' AND '2026-12-07';

-- 232
SELECT round(sum(quantity)/1.0,0) q, sum(net-cost) m FROM order_items WHERE category='لوازم گوشی' AND business_date BETWEEN '2026-12-08' AND '2026-12-14';

-- 233
SELECT order_id, branch, business_date, net FROM orders WHERE status='COMPLETED' AND business_date >= '2026-12-01' ORDER BY order_id;

-- 234
SELECT count(*) AS n, sum(net) AS s FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 235
SELECT sum(amount), count(*) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22';

-- 236
SELECT business_date, count(*), sum(net) FROM orders WHERE status='COMPLETED' AND business_date>='2026-12-01' GROUP BY 1 ORDER BY 1;

-- 237
SELECT category, sum(quantity), sum(net) FROM order_items WHERE business_date>='2026-12-01' GROUP BY 1 ORDER BY 3 DESC;

-- 238
SELECT status, count(*), sum(gross), sum(discount), sum(net), sum(tax), sum(shipping) FROM orders WHERE business_date>='2026-12-01' GROUP BY status;

-- 239
SELECT branch, count(*), sum(net) FROM orders WHERE status='COMPLETED' AND business_date>='2026-12-01' GROUP BY branch ORDER BY 3 DESC;

-- 240
SELECT channel, count(*), sum(net) FROM orders WHERE status='COMPLETED' AND business_date>='2026-12-01' GROUP BY channel ORDER BY 3 DESC;

-- 241
SELECT count(*), sum(net), sum(net)/count(*) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21';

-- 242
SELECT count(*), sum(net), sum(net)/count(*) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-21';

-- 243
SELECT (SELECT sum(net) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21')*100.0/(SELECT sum(net) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-01' AND '2026-11-21')-100;

-- 244
SELECT count(*), sum(net), sum(discount), sum(tax), sum(shipping), min(business_date), max(business_date) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-22' AND '2026-12-21';

-- 245
SELECT branch, count(*), sum(net) FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-22' AND '2026-12-21' GROUP BY branch ORDER BY 3 DESC;

-- 246
SELECT count(*), sum(amount) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-11-22' AND '2026-12-21';

-- 247
SELECT count(*) FROM orders WHERE business_date='2026-12-22';

-- 248
SELECT order_id, business_date, hour_of_day, branch, channel, employee, net FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-21' ORDER BY business_date DESC, hour_of_day DESC, order_id DESC LIMIT 15;

-- 249
SELECT count(*), sum(net) FROM orders WHERE status='COMPLETED' AND business_date='2026-12-21';

-- 250
SELECT order_id, branch, business_date, hour_of_day, channel, employee, gross, discount, net, tax, shipping FROM orders WHERE status='COMPLETED' AND business_date >= '2026-12-01' AND business_date <= '2026-12-22' ORDER BY business_date, order_id;

-- 251
SELECT COUNT(*) AS orders, SUM(net) AS sales, ROUND(AVG(net),1) AS aov, SUM(discount) AS discount, MIN(business_date) AS first_day, MAX(business_date) AS last_day, SUM(net) FILTER (WHERE business_date <= '2026-12-21') AS sales_full_days, COUNT(*) FILTER (WHERE business_date='2026-12-22') AS today_orders, (SELECT COALESCE(SUM(amount),0) FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN '2026-12-01' AND '2026-12-22') AS refunds FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22';

-- 252
SELECT branch, COUNT(*) AS orders, SUM(net) AS sales FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22' GROUP BY branch ORDER BY sales DESC;

-- 253
SELECT COUNT(*) AS orders, SUM(net) AS sales, MIN(business_date) AS first_day, MAX(business_date) AS last_day FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-11-22' AND '2026-12-21';

-- 254
SELECT business_date, COUNT(*) AS orders, SUM(net) AS sales FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22' GROUP BY business_date ORDER BY business_date;

-- 255
WITH m AS (SELECT * FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-01' AND '2026-12-22') SELECT order_id, branch, business_date, hour_of_day, channel, employee, customer_id, gross, discount, net, tax, shipping FROM m WHERE net = (SELECT MAX(net) FROM m);

-- 256
SELECT product, quantity, unit_price, net FROM order_items WHERE order_id=41241 ORDER BY net DESC;

-- 257
SELECT count(*) FROM orders;

-- 258
SELECT date_trunc('week',business_date)::date wk, count(*) FILTER (WHERE status='COMPLETED') orders, count(*) FILTER (WHERE status='CANCELLED') canc, sum(net) FILTER (WHERE status='COMPLETED') sales, round(sum(net) FILTER (WHERE status='COMPLETED')/nullif(count(*) FILTER (WHERE status='COMPLETED'),0),1) aov, sum(discount) FILTER (WHERE status='COMPLETED') disc, count(DISTINCT business_date) days, min(business_date), max(business_date) FROM orders WHERE business_date>='2026-10-19' GROUP BY 1 ORDER BY 1;

-- 259
SELECT date_trunc('week',business_date)::date wk, branch, channel, count(*) orders, sum(net) sales, round(avg(net),1) aov FROM orders WHERE status='COMPLETED' AND business_date>='2026-11-16' AND business_date<'2026-12-21' GROUP BY 1,2,3 ORDER BY 2,3,1;

-- 260
SELECT business_date, weekday, branch, count(*) orders, sum(net) sales FROM orders WHERE status='COMPLETED' AND business_date>='2026-11-30' GROUP BY 1,2,3 ORDER BY 3,1;

-- 261
SELECT to_char(business_date,'YYYY-MM-DD Dy') d, min(weekday) wd, branch, count(*) FILTER (WHERE status='COMPLETED') orders, count(*) FILTER (WHERE status='CANCELLED') canc, sum(net) FILTER (WHERE status='COMPLETED') sales, min(hour_of_day) FILTER (WHERE hour_of_day>1) first_h, max(hour_of_day) last_h FROM orders WHERE business_date>='2026-12-07' GROUP BY business_date,branch ORDER BY branch,business_date;

-- 262
SELECT branch, CASE WHEN business_date>='2026-12-16' THEN 'w_16_20' ELSE 'w_09_13' END p, CASE WHEN hour_of_day BETWEEN 2 AND 17 THEN 'until17' ELSE 'after17' END slot, count(*) orders, sum(net) sales FROM orders WHERE status='COMPLETED' AND (business_date BETWEEN '2026-12-16' AND '2026-12-20' OR business_date BETWEEN '2026-12-09' AND '2026-12-13') GROUP BY 1,2,3 ORDER BY 1,3,2;

-- 263
SELECT branch, channel, sum(net) FILTER (WHERE business_date<='2026-12-13') prev, sum(net) FILTER (WHERE business_date>'2026-12-13') last, sum(net) FILTER (WHERE business_date>'2026-12-13') - sum(net) FILTER (WHERE business_date<='2026-12-13') diff FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1,2 ORDER BY 1,2;

-- 264
SELECT branch, product, sum(quantity) FILTER (WHERE business_date<='2026-12-13') q_prev, sum(quantity) FILTER (WHERE business_date>'2026-12-13') q_last, sum(net) FILTER (WHERE business_date<='2026-12-13') prev, sum(net) FILTER (WHERE business_date>'2026-12-13') last FROM order_items WHERE business_date BETWEEN '2026-12-07' AND '2026-12-20' AND branch='مرکزی' GROUP BY 1,2 ORDER BY coalesce(sum(net) FILTER (WHERE business_date>'2026-12-13'),0)-coalesce(sum(net) FILTER (WHERE business_date<='2026-12-13'),0) LIMIT 6;

-- 265
WITH t AS (SELECT sum(net) FILTER (WHERE business_date>='2026-12-14') l, sum(net) FILTER (WHERE business_date<'2026-12-14') p, sum(net) FILTER (WHERE business_date>='2026-12-14' AND branch='شمال') nl, sum(net) FILTER (WHERE business_date<'2026-12-14' AND branch='شمال') np FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-12-07' AND '2026-12-20') SELECT l,p,l-p diff, round(100*(l-p)/p,1) pct, nl,np,nl-np ndiff, round(100*(nl-np)/np,1) npct, (l-nl) cl,(p-np) cp, round(100*((l-nl)-(p-np))/(p-np),1) cpct FROM t;

-- 266
SELECT CASE WHEN business_date>='2026-12-16' THEN '16_20' ELSE '09_13' END p, CASE WHEN hour_of_day BETWEEN 2 AND 17 THEN 'until17' ELSE 'after17' END slot, count(*) orders, sum(net) sales FROM orders WHERE branch='شمال' AND status='COMPLETED' AND (business_date BETWEEN '2026-12-16' AND '2026-12-20' OR business_date BETWEEN '2026-12-09' AND '2026-12-13') GROUP BY 1,2 ORDER BY 2,1;

-- 267
SELECT sum(net) FILTER (WHERE business_date BETWEEN '2026-11-16' AND '2026-11-22') w1, sum(net) FILTER (WHERE business_date BETWEEN '2026-11-23' AND '2026-11-29') w2, sum(net) FILTER (WHERE business_date BETWEEN '2026-11-30' AND '2026-12-06') w3, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-07' AND '2026-12-13') w4, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-14' AND '2026-12-20') w5 FROM orders WHERE status='COMPLETED';

-- 268
SELECT business_date, branch, sum(quantity) q, max(hour_of_day) last_h FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-12-16' AND '2026-12-21' GROUP BY 1,2 ORDER BY 1,2;

-- 269
SELECT branch, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-10' AND '2026-12-13') prev_thu_sun, sum(quantity) FILTER (WHERE business_date BETWEEN '2026-12-10' AND '2026-12-13') q_prev, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-17' AND '2026-12-20') last_thu_sun FROM order_items WHERE product='هدفون نویزگیر' AND business_date BETWEEN '2026-12-10' AND '2026-12-20' GROUP BY 1;

-- 270
SELECT sum(net) FILTER (WHERE business_date BETWEEN '2026-12-09' AND '2026-12-13' AND hour_of_day BETWEEN 18 AND 23) prev_evening, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-09' AND '2026-12-13' AND NOT (hour_of_day BETWEEN 18 AND 23)) prev_day, sum(net) FILTER (WHERE business_date BETWEEN '2026-12-16' AND '2026-12-20') last_all FROM orders WHERE status='COMPLETED' AND branch='شمال';

-- 271
SELECT min(business_date), max(business_date), count(*) FROM orders;

-- 272
SELECT date_trunc('week',business_date)::date wk, count(DISTINCT business_date) days, count(DISTINCT branch) br, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') sales, round(sum(net) FILTER (WHERE status='COMPLETED')/nullif(count(*) FILTER (WHERE status='COMPLETED'),0),1) aov, count(*) FILTER (WHERE status='CANCELLED') cn, sum(gross) FILTER (WHERE status='CANCELLED') cg FROM orders GROUP BY 1 ORDER BY 1;

-- 273
SELECT to_char(min(business_date),'YYYY-MM-DD Dy') mn, to_char(max(business_date),'YYYY-MM-DD Dy') mx FROM orders;

-- 274
WITH w AS (SELECT date_trunc('week',business_date)::date wk, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') s, count(*) FILTER (WHERE status='CANCELLED') cn, coalesce(sum(gross) FILTER (WHERE status='CANCELLED'),0) cg FROM orders WHERE business_date<'2026-12-21' GROUP BY 1), b AS (SELECT 'a_last' p, * FROM w WHERE wk='2026-12-14' UNION ALL SELECT 'b_prev', * FROM w WHERE wk='2026-12-07' UNION ALL SELECT 'c_4wk_to_1207', * FROM w WHERE wk BETWEEN '2026-11-16' AND '2026-12-07' UNION ALL SELECT 'd_8wk_to_1207', * FROM w WHERE wk BETWEEN '2026-10-19' AND '2026-12-07' UNION ALL SELECT 'e_all_full_before', * FROM w WHERE wk BETWEEN '2026-07-06' AND '2026-12-07') SELECT p, count(*) wks, round(avg(s)) avg_s, min(s), max(s), round(stddev_samp(s)) sd_s, round(avg(n),1) avg_n, min(n), max(n), round(stddev_samp(n),1) sd_n, round(sum(s)/sum(n),1) aov, min(round(s/n,1)) min_aov, max(round(s/n,1)) max_aov, round(avg(cn),1) avg_cn, round(avg(cg)) avg_cg FROM b GROUP BY p ORDER BY p;

-- 275
SELECT to_char(mon,'YYYY-MM-DD Dy') monday, count(DISTINCT business_date) days, count(DISTINCT branch) br, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') sales, round(sum(net) FILTER (WHERE status='COMPLETED')/nullif(count(*) FILTER (WHERE status='COMPLETED'),0),1) aov, count(*) FILTER (WHERE status='CANCELLED') cn, sum(gross) FILTER (WHERE status='CANCELLED') cg FROM (SELECT o.*, business_date-(weekday-1) AS mon FROM orders o) x GROUP BY mon ORDER BY mon;

-- 276
WITH w AS (SELECT mon, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') s, count(*) FILTER (WHERE status='CANCELLED') cn, sum(gross) FILTER (WHERE status='CANCELLED') cg FROM (SELECT o.*, business_date-(weekday-1) AS mon FROM orders o) x GROUP BY mon), b AS (SELECT 'a_last' p, mon,n,s,cn,cg FROM w WHERE mon=DATE '2026-12-14' UNION ALL SELECT 'b_prev', mon,n,s,cn,cg FROM w WHERE mon=DATE '2026-12-07' UNION ALL SELECT 'c_4wk', mon,n,s,cn,cg FROM w WHERE mon BETWEEN DATE '2026-11-16' AND DATE '2026-12-07' UNION ALL SELECT 'd_8wk', mon,n,s,cn,cg FROM w WHERE mon BETWEEN DATE '2026-10-19' AND DATE '2026-12-07' UNION ALL SELECT 'e_all23', mon,n,s,cn,cg FROM w WHERE mon BETWEEN DATE '2026-07-06' AND DATE '2026-12-07') SELECT p, count(*) wks, round(avg(s)) avg_s, min(s) min_s, max(s) max_s, round(stddev_samp(s)) sd_s, round(avg(n),1) avg_n, min(n) min_n, max(n) max_n, round(stddev_samp(n),1) sd_n, round(sum(s)/sum(n),1) aov, round(min(s/n),1) min_aov, round(max(s/n),1) max_aov, round(avg(cn),1) avg_cn, round(avg(cg)) avg_cg FROM b GROUP BY p ORDER BY p;

-- 277
WITH w AS (SELECT mon, count(*) n, sum(net) s FROM (SELECT o.*, business_date-(weekday-1) AS mon FROM orders o WHERE status='COMPLETED') x GROUP BY mon), l AS (SELECT n,s FROM w WHERE mon=DATE '2026-12-14'), b AS (SELECT 'prev' p, n*1.0 n, s*1.0 s FROM w WHERE mon=DATE '2026-12-07' UNION ALL SELECT '4wk', avg(n*1.0), avg(s) FROM w WHERE mon BETWEEN DATE '2026-11-16' AND DATE '2026-12-07' UNION ALL SELECT '8wk', avg(n*1.0), avg(s) FROM w WHERE mon BETWEEN DATE '2026-10-19' AND DATE '2026-12-07') SELECT p, round(l.s-b.s) d_sales, round(100*(l.s-b.s)/b.s,1) pct, round(l.n-b.n,1) d_n, round(100*(l.n-b.n)/b.n,1) pct_n, round(100*((l.s*1.0/l.n)/(b.s/b.n)-1),2) pct_aov, round((l.n-b.n)*b.s/b.n) count_effect, round((l.s*1.0/l.n-b.s/b.n)*l.n) value_effect FROM b, l;

-- 278
SELECT to_char(business_date,'MM-DD Dy') d, branch, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') s, min(CASE WHEN hour_of_day<2 THEN hour_of_day+24 ELSE hour_of_day END) h1, max(CASE WHEN hour_of_day<2 THEN hour_of_day+24 ELSE hour_of_day END) h2, count(*) FILTER (WHERE status='CANCELLED') cn FROM orders WHERE business_date>=DATE '2026-12-07' GROUP BY business_date,branch ORDER BY business_date,branch;

-- 279
WITH d AS (SELECT branch,business_date, weekday, count(*) n FROM orders WHERE status='COMPLETED' AND business_date<DATE '2026-12-21' GROUP BY branch,business_date,weekday), a AS (SELECT branch, weekday, avg(n*1.0) a FROM d GROUP BY branch,weekday) SELECT to_char(business_date,'YYYY-MM-DD Dy') d, d.branch, n, round(a) avg_n FROM d JOIN a ON a.branch=d.branch AND a.weekday=d.weekday WHERE n<0.75*a ORDER BY business_date, d.branch;

-- 280
SELECT count(*) branch_days, count(DISTINCT branch) branches, count(DISTINCT business_date) days FROM (SELECT DISTINCT branch,business_date FROM orders) x;

-- 281
SELECT to_char(mon,'MM-DD') monday, count(*) n, sum(amount) a FROM (SELECT business_date-(CAST(EXTRACT(ISODOW FROM business_date) AS int)-1) AS mon, amount FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date BETWEEN DATE '2026-10-19' AND DATE '2026-12-20') x GROUP BY mon ORDER BY mon;

-- 282
SELECT branch, sum(CASE WHEN business_date>=DATE '2026-12-14' THEN net ELSE 0 END) last_s, round(sum(CASE WHEN business_date<DATE '2026-12-14' THEN net ELSE 0 END)/8) base_s, sum(CASE WHEN business_date>=DATE '2026-12-14' THEN 1 ELSE 0 END) last_n, round(sum(CASE WHEN business_date<DATE '2026-12-14' THEN 1 ELSE 0 END)/8.0,1) base_n FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-19' AND DATE '2026-12-20' GROUP BY branch;

-- 283
SELECT branch, CASE WHEN hour_of_day>=18 OR hour_of_day<2 THEN 'from18' ELSE 'before18' END part, CASE WHEN weekday<=2 THEN 'MonTue' ELSE 'WedSun' END dd, sum(CASE WHEN business_date>=DATE '2026-12-14' THEN net ELSE 0 END) last_s, round(sum(CASE WHEN business_date<DATE '2026-12-14' THEN net ELSE 0 END)/8) base_s, sum(CASE WHEN business_date>=DATE '2026-12-14' THEN 1 ELSE 0 END) last_n, round(sum(CASE WHEN business_date<DATE '2026-12-14' THEN 1 ELSE 0 END)/8.0,1) base_n FROM orders WHERE status='COMPLETED' AND business_date BETWEEN DATE '2026-10-19' AND DATE '2026-12-20' GROUP BY branch, CASE WHEN hour_of_day>=18 OR hour_of_day<2 THEN 'from18' ELSE 'before18' END, CASE WHEN weekday<=2 THEN 'MonTue' ELSE 'WedSun' END ORDER BY branch, dd, part;

-- 284
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select branch, case when weekday>=3 then 'WedSun' else 'MonTue' end d, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, channel, round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn, count(*) filter(where status='CANCELLED' and l=1) lc, round(count(*) filter(where status='CANCELLED' and b=1)/8.0,1) bc, count(*) filter(where status='CANCELLED' and p=1) pc from o group by 1,2,3,4 order by 1,2,3,4;

-- 285
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select channel,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o group by channel;

-- 286
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select weekday,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o group by weekday order by 1;

-- 287
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select hour_of_day,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o group by hour_of_day order by 1;

-- 288
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select branch,channel,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o group by branch,channel order by 1,2;

-- 289
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select branch,weekday,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn, max(case when l=1 then case when hour_of_day<2 then hour_of_day+24 else hour_of_day end end) lasth, count(*) filter(where status='CANCELLED' and l=1) lc from o group by branch,weekday order by 1,2;

-- 290
with o as (select *, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select hour_of_day,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o where branch='شمال' and weekday>=3 group by hour_of_day order by 1;

-- 291
with w as (select business_date-(weekday-1) wk, branch, case when weekday>=3 and (hour_of_day>=18 or hour_of_day<2) then 'WedSun_eve' when weekday>=3 then 'WedSun_day' else 'MonTue' end s, net, status from orders where business_date between date '2026-07-06' and date '2026-12-20'), g as (select branch,s,wk, sum(case when status='COMPLETED' then net else 0 end) v, sum(case when status='COMPLETED' then 1 else 0 end) n from w group by branch,s,wk) select branch,s,round(avg(v) filter(where wk between date '2026-10-19' and date '2026-12-07')) av8, round(stddev_samp(v) filter(where wk between date '2026-10-19' and date '2026-12-07')) sd8, round(min(v) filter(where wk<date '2026-12-14')) mn_all, round(max(v) filter(where wk<date '2026-12-14')) mx_all, round(sum(v) filter(where wk=date '2026-12-14')) lastv, round(avg(n) filter(where wk between date '2026-10-19' and date '2026-12-07'),1) an, round(stddev_samp(n) filter(where wk between date '2026-10-19' and date '2026-12-07'),1) sdn, min(n) filter(where wk<date '2026-12-14') mnn, sum(n) filter(where wk=date '2026-12-14') lastn from g group by branch,s order by 1,2;

-- 292
select business_date, branch, count(*) n, max(case when hour_of_day<2 then hour_of_day+24 else hour_of_day end) lasth, sum(case when status='CANCELLED' then 1 else 0 end) canc, sum(case when hour_of_day>=18 or hour_of_day<2 then 1 else 0 end) eve_n from orders where business_date between date '2026-12-14' and date '2026-12-21' group by business_date,branch order by 2,1;

-- 293
select business_date, branch, count(*) from orders where business_date between date '2026-07-01' and date '2026-12-21' group by business_date,branch having sum(case when hour_of_day>=18 or hour_of_day<2 then 1 else 0 end)=0;

-- 294
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20'), c as (select branch, case when weekday>=3 then 'WedSun' else 'MonTue' end d, s, sum(case when status='COMPLETED' then net*l else 0 end) ls, sum(case when status='COMPLETED' then net*b else 0 end)/8 bs, sum(case when status='COMPLETED' then net*p else 0 end) ps from o group by 1,2,3) select branch,d,s, round(ls-bs) d8, round(100*(ls-bs)/sum(ls-bs) over(),1) sh8, round(ls-ps) dp, round(100*(ls-ps)/sum(ls-ps) over(),1) shp from c order by 4;

-- 295
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select weekday,channel,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o where branch='شمال' and s='eve' and weekday>=3 group by weekday,channel order by 1,2;

-- 296
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select weekday,s,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o where weekday>=3 and branch='شمال' group by weekday,s order by 1,2;

-- 297
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select weekday,s,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn from o where weekday>=3 and branch='مرکزی' group by weekday,s order by 1,2;

-- 298
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when business_date>=date '2026-12-07' and business_date<date '2026-12-14' then 1 else 0 end p, case when business_date<date '2026-12-14' then 1 else 0 end b from orders where business_date between date '2026-10-19' and date '2026-12-20') select branch,employee,s,round(sum(net*l) filter(where status='COMPLETED')) ls, round(sum(net*b) filter(where status='COMPLETED')/8) bs, round(sum(net*p) filter(where status='COMPLETED')) ps, count(*) filter(where status='COMPLETED' and l=1) ln, round(count(*) filter(where status='COMPLETED' and b=1)/8.0,1) bn, count(*) filter(where status='COMPLETED' and p=1) pn, count(distinct business_date) filter(where l=1) ldays, count(*) filter(where status='CANCELLED' and l=1) lc from o where branch='شمال' and weekday>=3 group by branch,employee,s order by 2,3;

-- 299
with d as (select business_date, weekday, sum(case when status='COMPLETED' then 1 else 0 end) n, sum(case when status='COMPLETED' then net else 0 end) v from orders where branch='مرکزی' and business_date between date '2026-07-01' and date '2026-12-13' group by 1,2) select round(avg(n),1), round(stddev_samp(n),1), max(n), round(max(v)) from d where weekday=5;

-- 300
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' when hour_of_day<14 then '09-13' else '14-17' end s, business_date-(weekday-1) wk, case when status='COMPLETED' then net else 0 end v, case when status='COMPLETED' then 1 else 0 end n from orders where business_date between date '2026-10-19' and date '2026-12-20'), x as (select o.*, case when wk=date '2026-12-14' then 1 else 0 end l, case when wk=date '2026-12-07' then 1 else 0 end p, case when wk<date '2026-12-14' then 1 else 0 end b from o) select branch, round(sum(v*l)-sum(v*b)/8) d8, round(100*(sum(v*l)-sum(v*b)/8)/(sum(sum(v*l)-sum(v*b)/8) over()),1) sh8, round(sum(v*l)-sum(v*p)) dp, round(100*(sum(v*l)-sum(v*p))/(sum(sum(v*l)-sum(v*p)) over()),1) shp, sum(n*l) ln, round(sum(n*b)/8.0,1) bn, sum(n*p) pn, round(sum(v*l)/sum(n*l),1) laov, round(sum(v*b)/sum(n*b),1) baov from x group by branch;

-- 301
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' when hour_of_day<14 then '09-13' else '14-17' end s, business_date-(weekday-1) wk, case when status='COMPLETED' then net else 0 end v, case when status='COMPLETED' then 1 else 0 end n from orders where business_date between date '2026-10-19' and date '2026-12-20'), x as (select o.*, case when wk=date '2026-12-14' then 1 else 0 end l, case when wk=date '2026-12-07' then 1 else 0 end p, case when wk<date '2026-12-14' then 1 else 0 end b from o) select channel, round(sum(v*l)-sum(v*b)/8) d8, round(100*(sum(v*l)-sum(v*b)/8)/(sum(sum(v*l)-sum(v*b)/8) over()),1) sh8, round(sum(v*l)-sum(v*p)) dp, round(100*(sum(v*l)-sum(v*p))/(sum(sum(v*l)-sum(v*p)) over()),1) shp, sum(n*l) ln, round(sum(n*b)/8.0,1) bn, sum(n*p) pn, round(sum(v*l)/sum(n*l),1) laov, round(sum(v*b)/sum(n*b),1) baov from x group by channel;

-- 302
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' when hour_of_day<14 then '09-13' else '14-17' end s, business_date-(weekday-1) wk, case when status='COMPLETED' then net else 0 end v, case when status='COMPLETED' then 1 else 0 end n from orders where business_date between date '2026-10-19' and date '2026-12-20'), x as (select o.*, case when wk=date '2026-12-14' then 1 else 0 end l, case when wk=date '2026-12-07' then 1 else 0 end p, case when wk<date '2026-12-14' then 1 else 0 end b from o) select weekday, round(sum(v*l)-sum(v*b)/8) d8, round(100*(sum(v*l)-sum(v*b)/8)/(sum(sum(v*l)-sum(v*b)/8) over()),1) sh8, round(sum(v*l)-sum(v*p)) dp, round(100*(sum(v*l)-sum(v*p))/(sum(sum(v*l)-sum(v*p)) over()),1) shp, sum(n*l) ln, round(sum(n*b)/8.0,1) bn, sum(n*p) pn, round(sum(v*l)/sum(n*l),1) laov, round(sum(v*b)/sum(n*b),1) baov from x group by weekday order by 1;

-- 303
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' when hour_of_day<14 then '09-13' else '14-17' end s, business_date-(weekday-1) wk, case when status='COMPLETED' then net else 0 end v, case when status='COMPLETED' then 1 else 0 end n from orders where business_date between date '2026-10-19' and date '2026-12-20'), x as (select o.*, case when wk=date '2026-12-14' then 1 else 0 end l, case when wk=date '2026-12-07' then 1 else 0 end p, case when wk<date '2026-12-14' then 1 else 0 end b from o) select branch,channel, round(sum(v*l)-sum(v*b)/8) d8, round(100*(sum(v*l)-sum(v*b)/8)/(sum(sum(v*l)-sum(v*b)/8) over()),1) sh8, round(sum(v*l)-sum(v*p)) dp, round(100*(sum(v*l)-sum(v*p))/(sum(sum(v*l)-sum(v*p)) over()),1) shp, sum(n*l) ln, round(sum(n*b)/8.0,1) bn, sum(n*p) pn, round(sum(v*l)/sum(n*l),1) laov, round(sum(v*b)/sum(n*b),1) baov from x group by branch,channel order by 1,2;

-- 304
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' when hour_of_day<14 then '09-13' else '14-17' end s, business_date-(weekday-1) wk, case when status='COMPLETED' then net else 0 end v, case when status='COMPLETED' then 1 else 0 end n from orders where business_date between date '2026-10-19' and date '2026-12-20'), x as (select o.*, case when wk=date '2026-12-14' then 1 else 0 end l, case when wk=date '2026-12-07' then 1 else 0 end p, case when wk<date '2026-12-14' then 1 else 0 end b from o), g as (select branch,s,wk, sum(v) v, sum(n) n from x where weekday>=3 and s<>'eve' group by branch,s,wk) select branch,s, round(sum(case when wk=date '2026-12-14' then v end)) lv, round(avg(case when wk<date '2026-12-14' then v end)) av, round(stddev_samp(case when wk<date '2026-12-14' then v end)) sd, round(min(case when wk<date '2026-12-14' then v end)) mn, round(max(case when wk<date '2026-12-14' then v end)) mx, sum(case when wk=date '2026-12-14' then n end) ln, round(avg(case when wk<date '2026-12-14' then n end),1) an, min(case when wk<date '2026-12-14' then n end) mnn, max(case when wk<date '2026-12-14' then n end) mxn from g group by branch,s order by 1,2;

-- 305
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when status='COMPLETED' then net else 0 end v from orders where business_date between date '2026-10-19' and date '2026-12-20'), c as (select branch,weekday,s, sum(v*l)-sum(v*(1-l))/8 d from o group by branch,weekday,s), t as (select c.*, round(100*d/sum(d) over(),1) sh from c) select branch,weekday,s,round(d) d8,sh from t where abs(sh)>=4 order by d;

-- 306
with o as (select *, case when hour_of_day>=18 or hour_of_day<2 then 'eve' else 'day' end s, case when business_date>=date '2026-12-14' then 1 else 0 end l, case when status='COMPLETED' then net else 0 end v from orders where business_date between date '2026-10-19' and date '2026-12-20'), c as (select branch,channel,s, case when weekday>=3 then 'WedSun' else 'MonTue' end g, sum(v*l)-sum(v*(1-l))/8 d from o group by 1,2,3,4), t as (select c.*, round(100*d/sum(d) over(),1) sh from c) select branch,channel,g,s,round(d) d8,sh from t where branch='شمال' and s='eve' and g='WedSun' order by d;

-- 307
WITH i AS (SELECT *, CASE WHEN business_date BETWEEN '2026-12-14' AND '2026-12-20' THEN 'L' ELSE 'B' END per, CASE WHEN business_date BETWEEN '2026-12-07' AND '2026-12-13' THEN 1 ELSE 0 END pw, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20'), a AS (SELECT sc, product, SUM(CASE WHEN per='B' THEN quantity END)/8.0 q0, SUM(CASE WHEN per='B' THEN gross END)/8.0 g0, SUM(CASE WHEN per='B' THEN discount END)/8.0 d0, COALESCE(SUM(CASE WHEN per='L' THEN quantity END),0) q1, COALESCE(SUM(CASE WHEN per='L' THEN gross END),0) g1, COALESCE(SUM(CASE WHEN per='L' THEN discount END),0) d1 FROM (SELECT 'all' sc, * FROM i UNION ALL SELECT 'excl_gap', * FROM i WHERE NOT gap) x GROUP BY sc, product), p AS (SELECT sc,'vs8w' cmp,product,q0,g0,d0,q1,g1,d1 FROM a UNION ALL SELECT sc,'vsPrev', product, SUM(CASE WHEN pw=1 THEN quantity ELSE 0 END), SUM(CASE WHEN pw=1 THEN gross ELSE 0 END), SUM(CASE WHEN pw=1 THEN discount ELSE 0 END), SUM(CASE WHEN per='L' THEN quantity ELSE 0 END), SUM(CASE WHEN per='L' THEN gross ELSE 0 END), SUM(CASE WHEN per='L' THEN discount ELSE 0 END) FROM (SELECT 'all' sc, * FROM i UNION ALL SELECT 'excl_gap', * FROM i WHERE NOT gap) x GROUP BY sc, product), t AS (SELECT sc,cmp,SUM(q0) tq0,SUM(q1) tq1,SUM(g0) tg0 FROM p GROUP BY sc,cmp) SELECT p.sc,p.cmp, ROUND(SUM((g1-d1)-(g0-d0))) net_chg, ROUND(MAX((tq1-tq0)*tg0/tq0)) volume, ROUND(SUM(q1*g0/NULLIF(q0,0)) - MAX(tq1*tg0/tq0)) mix, ROUND(SUM(g1 - q1*g0/NULLIF(q0,0))) price, ROUND(-SUM(d1-d0)) discount, ROUND(100*SUM(d0)/SUM(g0),2) disc_rate0, ROUND(100*SUM(d1)/SUM(g1),2) disc_rate1, ROUND(MAX(tq0)) q0, MAX(tq1) q1 FROM p JOIN t ON t.sc=p.sc AND t.cmp=p.cmp GROUP BY p.sc,p.cmp ORDER BY 1,2;

-- 308
WITH i AS (SELECT *, CASE WHEN business_date BETWEEN '2026-12-14' AND '2026-12-20' THEN 'L' ELSE 'B' END per, CASE WHEN business_date BETWEEN '2026-12-07' AND '2026-12-13' THEN 1 ELSE 0 END pw, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT category, ROUND(SUM(CASE WHEN per='B' THEN net END)/8.0) b, SUM(CASE WHEN pw=1 THEN net END) prev, SUM(CASE WHEN per='L' THEN net END) last, ROUND(SUM(CASE WHEN per='L' THEN net ELSE 0 END)-SUM(CASE WHEN per='B' THEN net END)/8.0) chg, ROUND(100*(SUM(CASE WHEN per='L' THEN net ELSE 0 END)/(SUM(CASE WHEN per='B' THEN net END)/8.0)-1),1) pct, ROUND(100*(SUM(CASE WHEN per='L' THEN net ELSE 0 END)/NULLIF(SUM(CASE WHEN pw=1 THEN net END),0)-1),1) pct_prev, ROUND(SUM(CASE WHEN per='L' AND NOT gap THEN net ELSE 0 END)-SUM(CASE WHEN per='B' AND NOT gap THEN net END)/8.0) chg_exgap, ROUND(100*(SUM(CASE WHEN per='L' AND NOT gap THEN net ELSE 0 END)/(SUM(CASE WHEN per='B' AND NOT gap THEN net END)/8.0)-1),1) pct_exgap FROM i GROUP BY category ORDER BY chg;

-- 309
WITH i AS (SELECT *, CASE WHEN business_date BETWEEN '2026-12-14' AND '2026-12-20' THEN 'L' ELSE 'B' END per, CASE WHEN business_date BETWEEN '2026-12-07' AND '2026-12-13' THEN 1 ELSE 0 END pw, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT product, category, ROUND(SUM(CASE WHEN per='B' THEN quantity END)/8.0) qb, SUM(CASE WHEN pw=1 THEN quantity END) qprev, SUM(CASE WHEN per='L' THEN quantity END) ql, ROUND(SUM(CASE WHEN per='L' THEN net ELSE 0 END)-SUM(CASE WHEN per='B' THEN net END)/8.0) chg, ROUND(100*(SUM(CASE WHEN per='L' THEN net ELSE 0 END)/(SUM(CASE WHEN per='B' THEN net END)/8.0)-1),1) pct, ROUND(SUM(CASE WHEN per='L' THEN net ELSE 0 END)-SUM(CASE WHEN pw=1 THEN net ELSE 0 END)) chg_prev, ROUND(SUM(CASE WHEN per='L' AND NOT gap THEN net ELSE 0 END)-SUM(CASE WHEN per='B' AND NOT gap THEN net END)/8.0) chg_exgap, ROUND(100*(SUM(CASE WHEN per='L' AND NOT gap THEN net ELSE 0 END)/(SUM(CASE WHEN per='B' AND NOT gap THEN net END)/8.0)-1),1) pct_exgap, MIN(CASE WHEN per='B' THEN unit_price END) pmin_b, MAX(CASE WHEN per='B' THEN unit_price END) pmax_b, MIN(CASE WHEN per='L' THEN unit_price END) pmin_l, MAX(CASE WHEN per='L' THEN unit_price END) pmax_l FROM i GROUP BY product,category ORDER BY chg;

-- 310
WITH i AS (SELECT *, CASE WHEN business_date BETWEEN '2026-12-14' AND '2026-12-20' THEN 'L' ELSE 'B' END per, CASE WHEN business_date BETWEEN '2026-12-07' AND '2026-12-13' THEN 1 ELSE 0 END pw, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT sc, per2, ROUND(COUNT(DISTINCT order_id)*1.0/MAX(w)) orders, ROUND(SUM(quantity)*1.0/COUNT(DISTINCT order_id),3) items, ROUND(COUNT(*)*1.0/COUNT(DISTINCT order_id),3) lines, ROUND(100*SUM(discount)/SUM(gross),2) disc FROM (SELECT y.*, sc FROM (SELECT i.*, per per2, CASE WHEN per='B' THEN 8 ELSE 1 END w FROM i UNION ALL SELECT i.*, 'P', 1 FROM i WHERE pw=1) y CROSS JOIN (VALUES ('all'),('excl_gap')) s(sc) WHERE sc='all' OR NOT gap) z GROUP BY sc,per2 ORDER BY 1,2;

-- 311
SELECT business_date, weekday, SUM(CASE WHEN product='هدفون نویزگیر' AND branch='مرکزی' THEN quantity ELSE 0 END) cz_m, SUM(CASE WHEN product='هدفون نویزگیر' AND branch='شمال' THEN quantity ELSE 0 END) cz_n, MAX(CASE WHEN product='هدفون نویزگیر' AND branch='مرکزی' THEN hour_of_day END) last_m, COUNT(DISTINCT CASE WHEN branch='مرکزی' THEN order_id END) om, COUNT(DISTINCT CASE WHEN branch='شمال' THEN order_id END) on_ FROM order_items WHERE business_date>='2026-12-01' GROUP BY business_date, weekday ORDER BY business_date;

-- 312
SELECT wk, branch, SUM(CASE WHEN product='هدفون نویزگیر' THEN quantity ELSE 0 END) headphones, SUM(CASE WHEN product='اساپلیکیشنر بلوتوث' THEN quantity ELSE 0 END) shirazi, ROUND(100.0*COUNT(DISTINCT CASE WHEN product='هدفون نویزگیر' THEN order_id END)/COUNT(DISTINCT order_id),1) cz_pct_orders FROM (SELECT *, business_date-(weekday-1) wk FROM order_items WHERE business_date>='2026-10-19') t GROUP BY wk, branch ORDER BY branch, wk;

-- 313
SELECT product, branch, MIN(business_date) first_d, MAX(business_date) last_d, COUNT(DISTINCT business_date) days, SUM(quantity) q FROM order_items WHERE category='لوازم سفر' GROUP BY product, branch;

-- 314
SELECT * FROM products ORDER BY category, product;

-- 315
WITH g AS (SELECT branch, business_date, product, SUM(quantity) q FROM order_items WHERE business_date BETWEEN '2026-12-07' AND '2026-12-21' GROUP BY 1,2,3), d AS (SELECT DISTINCT branch, business_date FROM g), p AS (SELECT branch, product, SUM(q)/14.0 avgq FROM g GROUP BY 1,2) SELECT d.branch, p.product, d.business_date, ROUND(p.avgq,1) avg_day FROM d JOIN p ON p.branch=d.branch LEFT JOIN g ON g.branch=d.branch AND g.business_date=d.business_date AND g.product=p.product WHERE g.q IS NULL AND p.avgq>=5 ORDER BY 1,2,3;

-- 316
WITH i AS (SELECT *, CASE WHEN business_date>='2026-12-14' THEN 'L' ELSE 'B' END per, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT branch, CASE WHEN weekday>=4 THEN 'Thu-Sun' ELSE 'Mon-Wed' END d, gap, ROUND(SUM(CASE WHEN per='B' THEN quantity ELSE 0 END)/8.0,1) cz_qb, SUM(CASE WHEN per='L' THEN quantity ELSE 0 END) cz_ql, ROUND(SUM(CASE WHEN per='B' THEN net ELSE 0 END)/8.0) cz_nb, SUM(CASE WHEN per='L' THEN net ELSE 0 END) cz_nl FROM i WHERE product='هدفون نویزگیر' GROUP BY 1,2,3 ORDER BY 1,2,3;

-- 317
WITH i AS (SELECT *, CASE WHEN business_date>='2026-12-14' THEN 'L' ELSE 'B' END per, (branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<2)) gap FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT branch, per, ROUND(COUNT(DISTINCT order_id)/CASE WHEN per='B' THEN 8.0 ELSE 1 END,1) orders, ROUND(SUM(quantity)*1.0/COUNT(DISTINCT order_id),3) items, ROUND(SUM(net)/COUNT(DISTINCT order_id),1) aov, ROUND(SUM(CASE WHEN category='محصولات صوتی' THEN quantity ELSE 0 END)*100.0/COUNT(DISTINCT order_id),1) audio_per100 FROM i WHERE weekday>=4 AND NOT gap GROUP BY branch,per ORDER BY 1,2;

-- 318
WITH x AS (SELECT CASE WHEN business_date>='2026-12-14' THEN 'L' ELSE 'B' END p, CASE WHEN branch='شمال' AND weekday>=3 AND (hour_of_day>=18 OR hour_of_day<=1) THEN '1gap' WHEN product='هدفون نویزگیر' AND weekday>=4 THEN '2headphonesThuSun' WHEN product='هدفون نویزگیر' THEN '3headphonesMonWed' WHEN weekday>=4 THEN '4otherThuSun' ELSE '5otherMonWed' END seg, branch, net FROM order_items WHERE business_date BETWEEN '2026-10-19' AND '2026-12-20') SELECT seg, branch, ROUND(SUM(net) FILTER (WHERE p='L')) l, ROUND(SUM(net) FILTER (WHERE p='B')/8) b, ROUND(COALESCE(SUM(net) FILTER (WHERE p='L'),0)-SUM(net) FILTER (WHERE p='B')/8) d FROM x GROUP BY 1,2 ORDER BY 1,2;

-- 319
WITH d AS (SELECT DISTINCT branch,business_date FROM orders), c AS (SELECT branch,business_date,SUM(quantity) q FROM order_items WHERE product='هدفون نویزگیر' GROUP BY 1,2) SELECT d.branch, COUNT(*) days, COUNT(*) FILTER (WHERE c.q IS NULL) zero_days, MIN(d.business_date) FILTER (WHERE c.q IS NULL) first_zero, MAX(d.business_date) FILTER (WHERE c.q IS NULL) last_zero, MIN(c.q) FILTER (WHERE d.business_date<'2026-12-14') minq FROM d LEFT JOIN c USING(branch,business_date) WHERE d.business_date<='2026-12-21' GROUP BY 1;

-- 320
SELECT business_date, branch, COUNT(*) FILTER (WHERE status='COMPLETED') n, ROUND(SUM(net) FILTER (WHERE status='COMPLETED')) net, ROUND(SUM(net) FILTER (WHERE status='COMPLETED' AND (hour_of_day>=18 OR hour_of_day<=1))) eve FROM orders WHERE weekday=1 AND business_date>='2026-10-19' GROUP BY 1,2 ORDER BY 2,1;

-- 321
SELECT branch, business_date, SUM(quantity) q, ROUND(SUM(net)) net FROM order_items WHERE product='هدفون نویزگیر' AND weekday=1 AND business_date>='2026-10-19' GROUP BY 1,2 ORDER BY 1,2;

-- 322
SELECT date_trunc('week',business_date)::date wk, ROUND(SUM(net) FILTER (WHERE hour_of_day BETWEEN 9 AND 13)) m, ROUND(SUM(net) FILTER (WHERE hour_of_day BETWEEN 14 AND 17)) a, ROUND(SUM(net) FILTER (WHERE hour_of_day BETWEEN 9 AND 13 AND product='هدفون نویزگیر')) m_cz FROM order_items WHERE branch='شمال' AND weekday>=3 AND business_date BETWEEN '2026-10-19' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 323
SELECT business_date, MIN(hour_of_day) h0, MAX(hour_of_day) h1, COUNT(*) n, COUNT(*) FILTER (WHERE status='COMPLETED') c, ROUND(SUM(net)) net FROM orders WHERE branch='شمال' AND business_date>='2026-12-14' AND business_date<='2026-12-21' GROUP BY 1 ORDER BY 1;

-- 324
SELECT branch,business_date,COUNT(*) n, ROUND(SUM(amount)) amt, string_agg(DISTINCT reason,' | ') FROM (SELECT * FROM transactions WHERE type = 'REFUND') AS refunds WHERE business_date>='2026-12-14' GROUP BY 1,2 ORDER BY 1,2;

-- 325
SELECT business_date-(weekday-1) wk, ROUND(SUM(net) FILTER (WHERE hour_of_day BETWEEN 9 AND 13)) m, ROUND(SUM(net) FILTER (WHERE hour_of_day BETWEEN 14 AND 17)) a, ROUND(SUM(net) FILTER (WHERE hour_of_day>=18 OR hour_of_day<=1)) e FROM order_items WHERE branch='شمال' AND weekday>=3 AND business_date BETWEEN '2026-10-19' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 326
SELECT CASE WHEN business_date>='2026-12-14' THEN 'L' ELSE 'B' END p, ROUND(SUM(net) FILTER (WHERE product='هدفون نویزگیر')/CASE WHEN MIN(business_date)>='2026-12-14' THEN 1 ELSE 8 END) cz, ROUND(SUM(net)/CASE WHEN MIN(business_date)>='2026-12-14' THEN 1 ELSE 8 END) total, ROUND(SUM(net) FILTER (WHERE category='محصولات صوتی')/CASE WHEN MIN(business_date)>='2026-12-14' THEN 1 ELSE 8 END) audio FROM order_items WHERE branch='مرکزی' AND weekday>=4 AND business_date BETWEEN '2026-10-19' AND '2026-12-20' GROUP BY 1;

-- 327
SELECT business_date-(weekday-1) wk, ROUND(SUM(net)) total FROM orders WHERE status='COMPLETED' AND business_date BETWEEN '2026-10-19' AND '2026-12-20' GROUP BY 1 ORDER BY 1;

-- 328
SELECT COUNT(*) FROM (SELECT * FROM transactions WHERE type = 'PAYMENT') AS p JOIN orders o USING(order_id) WHERE o.branch='شمال' AND p.business_date BETWEEN '2026-12-16' AND '2026-12-20' AND (o.hour_of_day>=18 OR o.hour_of_day<=1);

-- 329
WITH t AS (SELECT branch, business_date, SUM(net) net, COUNT(*) n, COALESCE(SUM(net) FILTER (WHERE hour_of_day>=18 OR hour_of_day<=1),0) eve FROM orders WHERE status='COMPLETED' AND weekday=1 AND business_date>='2026-10-19' GROUP BY branch,business_date) SELECT branch, ROUND(SUM(net) FILTER (WHERE business_date='2026-12-21')) d21, ROUND(SUM(net) FILTER (WHERE business_date BETWEEN '2026-10-19' AND '2026-12-07')/8) avg8, SUM(n) FILTER (WHERE business_date='2026-12-21') n21, ROUND(SUM(n) FILTER (WHERE business_date BETWEEN '2026-10-19' AND '2026-12-07')/8.0,1) navg, ROUND(SUM(eve) FILTER (WHERE business_date='2026-12-21')) e21, ROUND(SUM(eve) FILTER (WHERE business_date BETWEEN '2026-10-19' AND '2026-12-07')/8) eavg FROM t GROUP BY branch;

-- 330
SELECT branch, SUM(quantity) FILTER (WHERE business_date='2026-12-21') cz21, ROUND(SUM(quantity) FILTER (WHERE business_date BETWEEN '2026-10-19' AND '2026-12-07')/8.0,1) czavg FROM order_items WHERE product='هدفون نویزگیر' AND weekday=1 GROUP BY branch;

-- ---------- Part 2

-- 331
SELECT business_date, count(*) FILTER (WHERE status='COMPLETED') n, sum(net) FILTER (WHERE status='COMPLETED') net, round(sum(net) FILTER (WHERE status='COMPLETED')/count(*) FILTER (WHERE status='COMPLETED'),1) aov, count(*) FILTER (WHERE status='CANCELLED') c FROM orders WHERE business_date IN ('2026-12-21','2026-12-14','2026-12-07','2026-11-30','2026-11-23') GROUP BY 1 ORDER BY 1; SELECT 1;

-- 332
SELECT CAST(business_date - (weekday-1) * INTERVAL '1' DAY AS date) wk, sum(quantity) q, sum(net-cost) m FROM order_items WHERE category='لوازم گوشی' AND business_date BETWEEN '2026-12-07' AND '2026-12-20' GROUP BY 1; SELECT 1;
