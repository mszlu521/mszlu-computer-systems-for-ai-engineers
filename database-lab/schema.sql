.bail on
PRAGMA foreign_keys = ON;

BEGIN IMMEDIATE;
CREATE TABLE tickets (
    id TEXT NOT NULL PRIMARY KEY,
    user_id TEXT NOT NULL,
    idempotency_key TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('pending', 'done')),
    created_at TEXT NOT NULL,
    UNIQUE (user_id, idempotency_key)
);

CREATE TABLE tasks (
    id TEXT NOT NULL PRIMARY KEY,
    ticket_id TEXT NOT NULL REFERENCES tickets(id),
    status TEXT NOT NULL CHECK (status IN ('queued', 'processing', 'done')),
    claimed_by TEXT,
    claimed_at TEXT,
    created_at TEXT NOT NULL
);

CREATE TABLE audit_events (
    id TEXT NOT NULL PRIMARY KEY,
    ticket_id TEXT NOT NULL REFERENCES tickets(id),
    action TEXT NOT NULL,
    created_at TEXT NOT NULL
);

CREATE INDEX idx_tickets_user_status_created
    ON tickets(user_id, status, created_at DESC);
COMMIT;
