.bail on
PRAGMA foreign_keys = ON;

-- 外键能防止孤儿 task/audit，但不能保证每张 ticket 都已经有完整业务记录。
-- 先放入一张暂时不完整的 ticket，观察检查结果，再回滚这个教学数据。
BEGIN;
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-incomplete', 'u-500', 'request-incomplete', 'pending', '2026-11-01T10:30:00Z');

WITH ticket_state AS (
    SELECT
        tickets.id,
        COUNT(DISTINCT tasks.id) AS task_count,
        COUNT(DISTINCT audit_events.id) AS audit_count
    FROM tickets
    LEFT JOIN tasks ON tasks.ticket_id = tickets.id
    LEFT JOIN audit_events ON audit_events.ticket_id = tickets.id
    WHERE tickets.id IN ('t-001', 't-incomplete')
    GROUP BY tickets.id
)
SELECT id, task_count, audit_count,
       CASE WHEN task_count = 1 AND audit_count >= 1 THEN 'OK' ELSE 'BROKEN' END AS invariant
FROM ticket_state
ORDER BY id;

ROLLBACK;
