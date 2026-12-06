.bail on
PRAGMA foreign_keys = ON;

BEGIN;
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-001', 'u-100', 'request-001', 'pending', '2026-11-01T10:00:00Z');
INSERT INTO tasks (id, ticket_id, status, created_at)
VALUES ('task-001', 't-001', 'queued', '2026-11-01T10:00:01Z');
INSERT INTO audit_events (id, ticket_id, action, created_at)
VALUES ('audit-001', 't-001', 'accepted', '2026-11-01T10:00:01Z');
COMMIT;

SELECT tickets.id, tickets.status, tasks.status AS task_status, audit_events.action
FROM tickets
JOIN tasks ON tasks.ticket_id = tickets.id
JOIN audit_events ON audit_events.ticket_id = tickets.id
WHERE tickets.id = 't-001';
