.bail off
PRAGMA foreign_keys = ON;

BEGIN;
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-rollback', 'u-200', 'request-rollback', 'pending', '2026-11-01T10:05:00Z');
INSERT INTO tasks (id, ticket_id, status, created_at)
VALUES ('task-broken', 'ticket-does-not-exist', 'queued', '2026-11-01T10:05:01Z');
ROLLBACK;

SELECT COUNT(*) AS ticket_rows_after_rollback
FROM tickets
WHERE id = 't-rollback';
