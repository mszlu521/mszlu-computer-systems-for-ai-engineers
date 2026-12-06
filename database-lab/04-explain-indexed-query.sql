.bail on
EXPLAIN QUERY PLAN
SELECT id, created_at
FROM tickets
WHERE user_id = 'u-100' AND status = 'pending'
ORDER BY created_at DESC
LIMIT 20;
