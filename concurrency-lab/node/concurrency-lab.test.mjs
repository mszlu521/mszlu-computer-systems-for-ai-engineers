import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import test from "node:test";
import { fileURLToPath } from "node:url";
import { QUEUE_CAPACITY, runBoundedWorkload, runCancellation, runLostUpdate, runProtectedUpdate, runWorkload } from "./concurrency-lab.mjs";

test("workload completes every task without exceeding the worker limit", async () => {
  const result = await runWorkload();
  assert.equal(result.jobs, 24);
  assert.equal(result.max_workers, 3);
  assert.ok(result.max_active >= 1 && result.max_active <= result.max_workers);
  assert.equal(result.completed, result.jobs);
});

test("bounded admission rejects overflow and completes only accepted tasks", async () => {
  const result = await runBoundedWorkload();
  const accepted = Math.min(24, 3 + QUEUE_CAPACITY);
  assert.equal(result.accepted, accepted);
  assert.equal(result.rejected, 24 - accepted);
  assert.equal(result.completed, accepted);
  assert.ok(result.max_active <= result.max_workers);
});

test("direct CLI execution prints the workload and update results", () => {
  const script = fileURLToPath(new URL("./concurrency-lab.mjs", import.meta.url));
  const result = spawnSync(process.execPath, [script], { encoding: "utf8" });
  assert.equal(result.status, 0, result.stderr);
  const lines = result.stdout.trim().split(/\r?\n/).map((line) => JSON.parse(line));
  assert.equal(lines.length, 3);
  assert.equal(lines[0].completed, 24);
  assert.equal(lines[1].accepted, 7);
  assert.equal(lines[1].rejected, 17);
  assert.equal(lines[2].lost_update.actual, 1);
  assert.equal(lines[2].protected_update.actual, 2);
});

test("an await between reading and writing can lose an update", async () => {
  assert.deepEqual(await runLostUpdate(), { expected: 2, actual: 1 });
  assert.deepEqual(await runProtectedUpdate(), { expected: 2, actual: 2 });
});

test('observed cancellation stops the next effect and preserves an earlier effect', async () => {
  const result = await runCancellation();
  for (const [phase, count] of [['before_commit', 0], ['after_commit', 1]]) {
    assert.deepEqual(result[phase], {
      cancel_requested: true, worker_finished: true, committed_records: count,
    });
  }
});

test('without cancellation the next effect actually runs', async () => {
  const result = await runCancellation(false);
  for (const [phase, count] of [['before_commit', 1], ['after_commit', 2]]) {
    assert.deepEqual(result[phase], {
      cancel_requested: false, worker_finished: true, committed_records: count,
    });
  }
});
