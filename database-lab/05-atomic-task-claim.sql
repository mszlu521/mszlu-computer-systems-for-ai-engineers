.bail on
PRAGMA foreign_keys = ON;

-- 先准备一个可领取任务。真实 worker 不应先 SELECT 再盲目 UPDATE。
BEGIN;
INSERT INTO tickets (id, user_id, idempotency_key, status, created_at)
VALUES ('t-claim', 'u-400', 'request-claim', 'pending', '2026-11-01T10:20:00Z');
INSERT INTO tasks (id, ticket_id, status, created_at)
VALUES ('task-claim', 't-claim', 'queued', '2026-11-01T10:20:01Z');
COMMIT;

-- worker-a 只有在任务仍为 queued 且没有持有者时才能领取。
UPDATE tasks
SET status = 'processing', claimed_by = 'worker-a', claimed_at = '2026-11-01T10:21:00Z'
WHERE id = 'task-claim' AND status = 'queued' AND claimed_by IS NULL;
SELECT changes() AS worker_a_claimed;

-- 把这条语句当作 worker-b 的尝试：条件已不满足，所以影响行数应为 0。
UPDATE tasks
SET status = 'processing', claimed_by = 'worker-b', claimed_at = '2026-11-01T10:21:01Z'
WHERE id = 'task-claim' AND status = 'queued' AND claimed_by IS NULL;
SELECT changes() AS worker_b_claimed;

SELECT id, status, claimed_by
FROM tasks
WHERE id = 'task-claim';

-- 只有持有者才能完成任务；这是业务条件的一部分。
UPDATE tasks
SET status = 'done'
WHERE id = 'task-claim' AND status = 'processing' AND claimed_by = 'worker-a';
SELECT changes() AS worker_a_completed;
