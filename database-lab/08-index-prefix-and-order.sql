.bail on
CREATE TABLE lab_orders (
    id INTEGER PRIMARY KEY,
    status TEXT NOT NULL,
    created_at INTEGER NOT NULL
);

WITH RECURSIVE sequence(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM sequence WHERE n < 20000
)
INSERT INTO lab_orders (id, status, created_at)
SELECT n,
       CASE n % 5
           WHEN 0 THEN 'paid'
           WHEN 1 THEN 'pending'
           ELSE 'failed'
       END,
       n
FROM sequence;

SELECT COUNT(*) AS seeded_rows FROM lab_orders;

-- Before the composite index: expect a table scan and a temporary sort.
EXPLAIN QUERY PLAN
SELECT id, created_at
FROM lab_orders
WHERE status = 'paid' AND created_at >= 19900
ORDER BY created_at DESC
LIMIT 20;

CREATE INDEX idx_lab_orders_status_created_desc
    ON lab_orders(status, created_at DESC);

-- Both indexed columns: equality on the leading column, then a range/order.
EXPLAIN QUERY PLAN
SELECT id, created_at
FROM lab_orders
WHERE status = 'paid' AND created_at >= 19900
ORDER BY created_at DESC
LIMIT 20;

-- The leading column alone is also a usable left-prefix.
EXPLAIN QUERY PLAN
SELECT id, created_at
FROM lab_orders
WHERE status = 'paid'
ORDER BY created_at DESC
LIMIT 20;

-- created_at alone is not a left-prefix of this index.
EXPLAIN QUERY PLAN
SELECT id, created_at
FROM lab_orders
WHERE created_at >= 19990
ORDER BY created_at DESC
LIMIT 20;

PRAGMA index_list('lab_orders');

SELECT COUNT(*) AS matching_paid_rows
FROM lab_orders
WHERE status = 'paid' AND created_at >= 19900;
