.bail on
PRAGMA foreign_keys = ON;

CREATE TABLE idempotency_contract_demo (
    user_id TEXT NOT NULL,
    idempotency_key TEXT NOT NULL,
    request_fingerprint TEXT NOT NULL,
    response_json TEXT NOT NULL,
    created_at TEXT NOT NULL,
    PRIMARY KEY (user_id, idempotency_key)
);

BEGIN;
INSERT INTO idempotency_contract_demo
    (user_id, idempotency_key, request_fingerprint, response_json, created_at)
VALUES
    ('demo-user', 'request-007', 'fingerprint-A',
     '{"ticket_id":"t-idem-001","status":"accepted"}', '2026-11-08T10:00:00Z')
ON CONFLICT (user_id, idempotency_key) DO NOTHING;
COMMIT;

BEGIN;
INSERT INTO idempotency_contract_demo
    (user_id, idempotency_key, request_fingerprint, response_json, created_at)
VALUES
    ('demo-user', 'request-007', 'fingerprint-A',
     '{"ticket_id":"t-idem-002","status":"accepted"}', '2026-11-08T10:00:01Z')
ON CONFLICT (user_id, idempotency_key) DO NOTHING;
COMMIT;

SELECT 'same-payload-retry' AS scenario,
       CASE WHEN request_fingerprint = 'fingerprint-A' THEN 'REPLAY_STORED_RESPONSE' ELSE 'CONFLICT' END AS decision,
       response_json
FROM idempotency_contract_demo
WHERE user_id = 'demo-user' AND idempotency_key = 'request-007';

BEGIN;
INSERT INTO idempotency_contract_demo
    (user_id, idempotency_key, request_fingerprint, response_json, created_at)
VALUES
    ('demo-user', 'request-007', 'fingerprint-B',
     '{"ticket_id":"t-idem-003","status":"accepted"}', '2026-11-08T10:00:02Z')
ON CONFLICT (user_id, idempotency_key) DO NOTHING;
COMMIT;

SELECT 'different-payload-reuse' AS scenario,
       CASE WHEN request_fingerprint = 'fingerprint-B' THEN 'REPLAY_STORED_RESPONSE' ELSE '409_KEY_REUSED_WITH_DIFFERENT_REQUEST' END AS decision,
       response_json
FROM idempotency_contract_demo
WHERE user_id = 'demo-user' AND idempotency_key = 'request-007';
