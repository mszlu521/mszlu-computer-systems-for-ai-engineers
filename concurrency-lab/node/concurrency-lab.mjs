import { pathToFileURL } from "node:url";

const JOB_COUNT = 24;
const MAX_WORKERS = 3;
export const QUEUE_CAPACITY = 4;

export async function runWorkload(jobCount = JOB_COUNT) {
  let nextJob = 0;
  let active = 0;
  let peak = 0;
  let completed = 0;

  async function worker() {
    while (nextJob < jobCount) {
      nextJob += 1;
      active += 1;
      peak = Math.max(peak, active);
      await new Promise((resolve) => setTimeout(resolve, 10));
      active -= 1;
      completed += 1;
    }
  }

  await Promise.all(Array.from({ length: MAX_WORKERS }, () => worker()));
  return { jobs: jobCount, max_workers: MAX_WORKERS, max_active: peak, completed };
}

export async function runBoundedWorkload() {
  const accepted = Math.min(JOB_COUNT, MAX_WORKERS + QUEUE_CAPACITY);
  const result = await runWorkload(accepted);
  return {
    jobs: JOB_COUNT,
    max_workers: MAX_WORKERS,
    queue_capacity: QUEUE_CAPACITY,
    accepted,
    rejected: JOB_COUNT - accepted,
    max_active: result.max_active,
    completed: result.completed,
  };
}

export async function runLostUpdate() {
  let counter = 0;
  let arrived = 0;
  let release;
  const gate = new Promise((resolve) => { release = resolve; });

  async function incrementFromSnapshot() {
    const snapshot = counter;
    arrived += 1;
    if (arrived === 2) release();
    await gate;
    counter = snapshot + 1;
  }

  await Promise.all([incrementFromSnapshot(), incrementFromSnapshot()]);
  return { expected: 2, actual: counter };
}

export async function runProtectedUpdate() {
  let counter = 0;
  async function increment() {
    const next = counter + 1;
    counter = next;
  }
  await Promise.all([increment(), increment()]);
  return { expected: 2, actual: counter };
}

export async function runCancellation(requestCancel = true) {
  const results = {};
  for (const phase of ['before_commit', 'after_commit']) {
    const controller = new AbortController();
    let release;
    const checkpoint = new Promise((resolve) => { release = resolve; });
    let ready;
    const started = new Promise((resolve) => { ready = resolve; });
    let committed = 0;
    let finished = false;
    const worker = (async () => {
      try {
        if (phase === 'after_commit') committed += 1;
        ready();
        await checkpoint;
        if (controller.signal.aborted) return;
        committed += 1; // A synthetic effect after the cancellation checkpoint.
      } finally {
        finished = true;
      }
    })();
    await started;
    if (requestCancel) controller.abort();
    release();
    await worker;
    results[phase] = {
      cancel_requested: controller.signal.aborted,
      worker_finished: finished,
      committed_records: committed,
    };
  }
  return results;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  if (process.argv[2] === '--cancel') {
    process.stdout.write(`${JSON.stringify(await runCancellation())}\n`);
  } else {
  process.stdout.write(`${JSON.stringify(await runWorkload())}\n`);
  process.stdout.write(`${JSON.stringify(await runBoundedWorkload())}\n`);
  process.stdout.write(`${JSON.stringify({ lost_update: await runLostUpdate(), protected_update: await runProtectedUpdate() })}\n`);
  }
}

