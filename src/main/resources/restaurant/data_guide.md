[sql] ## Views for run_sql
[no sql] ## Views for query_data
Only the rows that this user may see exist.

orders: one row per closed or cancelled order. Open orders are not included.
  order_id, branch, business_date, weekday (1 = Monday), week_start, month_start, month_label, hour_of_day (0 to 23, when the order was opened; hours after midnight belong to the evening before), channel (DINE_IN, TAKEAWAY, DELIVERY), status (CLOSED, CANCELLED), employee (who took the order), guests (only for DINE_IN, otherwise 0), minutes_open (from opening to payment), gross, discount, net, tax, tip, cancelled_amount
  For a cancelled order guests, minutes_open and all amounts are NULL and cancelled_amount holds its value. Count closed orders with COUNT(net) or status = 'CLOSED'.
order_items: one row per item line of a closed order.
[costs]   order_id, branch, business_date, weekday, week_start, month_start, month_label, hour_of_day, channel, product, category, quantity, unit_price, gross, discount, net, cost
[no costs]   order_id, branch, business_date, weekday, week_start, month_start, month_label, hour_of_day, channel, product, category, quantity, unit_price, gross, discount, net
[costs] products: the menu as it is now. product, category, price, unit_cost, active
[no costs] products: the menu as it is now. product, category, price, active
payments: order_id, branch, business_date, month_start, month_label, method (CASH, CARD, ONLINE), amount (with tax and tips)
refunds: order_id, branch, business_date, month_start, month_label, method, amount, reason

week_start, month_start and month_label follow the calendar of this business. Group by them for weeks and months.
[sql] In a query with several views, or with the same view twice, filter each of them on business_date. Without this the query is too slow.

## Definitions
- Sales, revenue or turnover: SUM(net) of closed orders. After discounts, without tax and tips. Refunds are not subtracted; report them separately if they matter.
[costs] - Gross margin: SUM(net) - SUM(cost) in order_items. It is not net profit: wages, rent and other expenses are not in the data.
- Average order value: sales divided by the number of closed orders.
- Cancellation rate: cancelled orders divided by closed and cancelled orders.
- tip, tax and guests belong to an order. Never sum them after a join with order_items.
[no costs]
[no costs] This user may not see costs and margins. If they ask for profit, say that their access does not include it. The data is not missing, so do not call report_missing_data for it.

There is no data about stock, shifts, wages, other expenses, customers, reservations, suppliers, weather or competitors. If a question needs it, call report_missing_data once, say what is missing and answer the part that you can.
