.bail off
PRAGMA foreign_keys = ON;

INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-duplicate-first', 'u-300', 'same-request-key', 'pending', '2026-11-01T10:10:00Z');

INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-duplicate-second', 'u-300', 'same-request-key', 'pending', '2026-11-01T10:10:01Z');

SELECT user_id, idempotency_key, COUNT(*) AS ticket_count
FROM tickets
WHERE user_id = 'u-300' AND idempotency_key = 'same-request-key'
GROUP BY user_id, idempotency_key;
