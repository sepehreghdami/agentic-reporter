"""Mock data of the lab: Restaurant Two (tenant 2) and Café One (tenant 1), 1 July to 22 December 2026, 09:28.

    python mock_data.py <output folder>

Writes one CSV file per table, with the columns of DESIGN.md, Appendix B.2. Needs numpy. The seed is fixed, so the
data is the same every time. calendar_day is not written here: a migration of the application fills it.

Planted events, so that answers can be checked:
  E1  North takes no orders after 18:00 from Wed 16 Dec to Sun 20 Dec
  E2  Caesar salad cannot be sold from Thu 17 Dec to Sun 20 Dec, in both branches
  E3  cold drinks have 20% off from 1 to 7 Dec and sell more
  E4  the share of delivery grows slowly from 20% to 35%
  E5  employee 72 has far more cancelled orders since 1 Nov
  E6  the price of latte rises from 150 to 180 on 1 Nov, and it sells somewhat less
  E7  mushroom soup has not been sold since 10 Nov, although it is still on the menu
  E8  60% of burger orders get fries added
"""
import csv
import datetime as dt
import os
import sys

import numpy as np

rng = np.random.default_rng(20261222)
OUT = sys.argv[1] if len(sys.argv) > 1 else sys.exit("usage: python mock_data.py <output folder>")
os.makedirs(OUT, exist_ok=True)
D = dt.date
START, TODAY = D(2026, 7, 1), D(2026, 12, 22)
NOW = dt.datetime(2026, 12, 22, 9, 30)

CATEGORIES = [(1, 2, "نوشیدنی گرم"), (2, 2, "نوشیدنی سرد"), (3, 2, "سالاد"), (4, 2, "پیش‌غذا"), (5, 2, "غذای اصلی"), (6, 2, "دسر"), (7, 2, "سوپ"), (90, 1, "نوشیدنی")]
PRODUCTS = {  # id: (tenant, category, name, price, cost, weight)
    10: (2, 1, "لاته", 180, 55, 9), 11: (2, 1, "کاپوچینو", 160, 55, 6), 12: (2, 1, "چای", 60, 10, 7),
    20: (2, 2, "آیس لاته", 190, 70, 6), 21: (2, 2, "لیموناد", 120, 30, 5), 22: (2, 2, "موهیتو", 140, 35, 4),
    30: (2, 3, "سالاد سزار", 320, 130, 8), 31: (2, 3, "سالاد شیرازی", 155, 40, 4),
    40: (2, 4, "سیب‌زمینی سرخ‌کرده", 140, 35, 6), 41: (2, 4, "نان سیر", 110, 25, 5),
    50: (2, 5, "برگر", 420, 190, 10), 51: (2, 5, "پیتزا", 480, 170, 9), 52: (2, 5, "پاستا", 390, 140, 5), 53: (2, 5, "استیک", 950, 640, 2.2),
    60: (2, 6, "چیزکیک", 210, 90, 4), 61: (2, 6, "کیک شکلاتی", 180, 60, 3), 70: (2, 7, "سوپ قارچ", 130, 40, 2.5),
    900: (1, 90, "لاته", 210, 80, 5), 901: (1, 90, "چای", 70, 12, 5)}
BRANCHES = [(1, 1, "اصلی", "CAFE"), (3, 2, "مرکزی", "RESTAURANT"), (4, 2, "شمال", "RESTAURANT")]
STAFF = {1: [(61, "کاربر الف")], 3: [(71, "سارا"), (72, "رضا"), (73, "مینا")], 4: [(81, "علی"), (82, "نگار"), (83, "حسین")]}
HOURS = np.arange(9, 26)
HOUR_W = np.array([2, 3, 3, 7, 11, 9, 4, 3, 4, 6, 9, 13, 12, 8, 4, 1.5, 0.5])
WEEKDAY = [0.90, 0.92, 1.00, 1.25, 1.35, 1.00, 0.90]
BASE = {1: 25, 3: 95, 4: 62}
COLD = (20, 21, 22)
orders, items, payments, refunds = [], [], [], []


def price_of(p, day):
    return 150 if p == 10 and day < D(2026, 11, 1) else PRODUCTS[p][3]


def weights(tenant, day):
    ids = [p for p, v in PRODUCTS.items() if v[0] == tenant]
    w = []
    for p in ids:
        x = PRODUCTS[p][5]
        if p == 10 and day >= D(2026, 11, 1):
            x *= 0.80                                         # E6
        if p == 70 and day > D(2026, 11, 10):
            x = 0                                             # E7
        if p == 30 and D(2026, 12, 17) <= day <= D(2026, 12, 20):
            x = 0                                             # E2
        if p in COLD and D(2026, 12, 1) <= day <= D(2026, 12, 7):
            x *= 1.7                                          # E3
        w.append(x)
    w = np.array(w, float)
    return ids, w / w.sum()


oid = 10000
days = (TODAY - START).days + 1
for n in range(days):
    day = START + dt.timedelta(n)
    share = n / (days - 1)
    for branch, tenant, _, _ in BRANCHES:
        ids, w = weights(tenant, day)
        count = rng.poisson(BASE[branch] * WEEKDAY[day.weekday()] * (1 + 0.004 * n / 7))
        for hour in np.sort(rng.choice(HOURS, count, p=HOUR_W / HOUR_W.sum())):
            if branch == 4 and hour >= 18 and D(2026, 12, 16) <= day <= D(2026, 12, 20):
                continue                                      # E1
            opened = dt.datetime(day.year, day.month, day.day) + dt.timedelta(hours=int(hour), minutes=int(rng.integers(0, 60)))
            if opened > NOW:
                continue
            oid += 1
            p_delivery = 0.20 + 0.15 * share                  # E4
            channel = rng.choice(["DELIVERY", "TAKEAWAY", "DINE_IN"], p=[p_delivery, 0.2, 0.8 - p_delivery])
            employee = STAFF[branch][rng.integers(0, len(STAFF[branch]))][0]
            p_cancel = 0.11 if employee == 72 and day >= D(2026, 11, 1) else 0.02      # E5
            status = "CANCELLED" if rng.random() < p_cancel else "CLOSED"
            chosen = list(rng.choice(ids, min(len([x for x in w if x > 0]), int(rng.choice([1, 2, 3, 4], p=[.25, .40, .25, .10]))), replace=False, p=w))
            if 50 in chosen and 40 not in chosen and rng.random() < 0.6:
                chosen.append(40)                             # E8
            whole = rng.random() < 0.06
            sub = disc = 0
            for p in chosen:
                q, price = int(rng.choice([1, 2, 3], p=[.8, .17, .03])), price_of(p, day)
                off = 0.2 if p in COLD and D(2026, 12, 1) <= day <= D(2026, 12, 7) else 0.1 if whole else 0
                gross, d = q * price, round(q * price * off, 2)
                items.append((tenant, oid, p, q, price, PRODUCTS[p][4], gross, d, round(gross - d, 2)))
                sub, disc = sub + gross, disc + d
            net = round(sub - disc, 2)
            mean, sd = {"DINE_IN": (55, 13) if branch != 4 else (72, 15), "TAKEAWAY": (15, 4), "DELIVERY": (38, 8)}[channel]
            closed = opened + dt.timedelta(minutes=int(max(5, rng.normal(mean, sd))))
            tip = round(net * float(rng.uniform(.05, .10))) if channel == "DINE_IN" and rng.random() < .3 else 0
            guests = int(rng.integers(1, 7)) if channel == "DINE_IN" else 0
            tax = round(net * 0.1, 2)
            orders.append((oid, tenant, branch, day, f"{opened}+03:30", f"{closed}+03:30" if status == "CLOSED" else "", channel, status, employee, guests, sub, round(disc, 2), net, tax, tip))
            if status == "CLOSED":
                method = "ONLINE" if channel == "DELIVERY" and rng.random() < .7 else rng.choice(["CARD", "CASH"], p=[.86, .14])
                payments.append((tenant, oid, day, method, round(net + tax + tip, 2)))
                if rng.random() < 0.005:
                    refunds.append((tenant, oid, day + dt.timedelta(1), method, net, "کیفیت"))


def save(name, header, rows):
    with open(os.path.join(OUT, name + ".csv"), "w", encoding="utf-8", newline="") as f:
        c = csv.writer(f)
        c.writerow(header)
        c.writerows(rows)


save("tenant", ["id", "name", "amount_unit", "time_zone", "locale", "calendar", "week_start"], [(1, "کافه یک", "thousand toman", "Asia/Tehran", "fa-IR", "PERSIAN", 6), (2, "رستوران دو", "thousand toman", "Asia/Tehran", "fa-IR", "GREGORIAN", 1)])
save("branch", ["id", "tenant_id", "name", "kind", "time_zone"], [(b, t, n, k, "Asia/Tehran") for b, t, n, k in BRANCHES])
save("menu_category", ["id", "tenant_id", "name"], CATEGORIES)
save("product", ["id", "tenant_id", "category_id", "name", "price", "unit_cost"], [(p, *v[:5]) for p, v in PRODUCTS.items()])
save("employee", ["id", "tenant_id", "branch_id", "name", "display_name"], [(e, next(t for b2, t, _, _ in BRANCHES if b2 == b), b, n, n) for b, l in STAFF.items() for e, n in l])
save("sales_order", "id tenant_id branch_id business_date opened_at closed_at channel status employee_id guest_count subtotal discount_total net_total tax_total tip_total".split(), orders)
save("order_item", "tenant_id order_id product_id quantity unit_price unit_cost gross_amount discount_amount net_amount".split(), items)
save("payment", "tenant_id order_id business_date method amount".split(), payments)
save("refund", "tenant_id order_id business_date method amount reason".split(), refunds)
print(len(orders), "orders,", len(items), "items,", len(refunds), "refunds")
