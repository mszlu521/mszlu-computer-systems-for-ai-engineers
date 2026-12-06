import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdtemp, readFile, rm, writeFile } from "node:fs/promises";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";
import { run } from "./process-lab.mjs";

test("memory resets while file state persists", async () => {
  const directory = await mkdtemp(join(tmpdir(), "mszlu-process-lab-"));
  try {
    const path = join(directory, "state.txt");
    assert.equal((await run(path)).persisted_counter, 1);
    const second = await run(path);
    assert.equal(second.memory_counter, 1);
    assert.equal(second.persisted_counter, 2);
  } finally {
    await rm(directory, { recursive: true, force: true });
  }
});

test("separate OS processes restart memory and reuse file state", () => {
  const directory = mkdtempSync(join(tmpdir(), "mszlu-process-child-"));
  try {
    const path = join(directory, "state.txt");
    const script = fileURLToPath(new URL("./process-lab.mjs", import.meta.url));
    const results = [0, 1].map(() => spawnSync(process.execPath, [script, path], { encoding: "utf8" }));
    for (const result of results) assert.equal(result.status, 0, result.stderr);
    const first = JSON.parse(results[0].stdout);
    const second = JSON.parse(results[1].stdout);
    assert.equal(first.memory_counter, 1);
    assert.equal(second.memory_counter, 1);
    assert.equal(first.persisted_counter, 1);
    assert.equal(second.persisted_counter, 2);
    assert.equal(first.state_path, second.state_path);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});

test("corrupted state is rejected and preserved", async () => {
  const directory = await mkdtemp(join(tmpdir(), "mszlu-process-lab-"));
  try {
    const path = join(directory, "state.txt");
    await writeFile(path, "private or corrupted", "utf8");
    await assert.rejects(run(path), /non-negative integer/);
    assert.equal(await readFile(path, "utf8"), "private or corrupted");
  } finally {
    await rm(directory, { recursive: true, force: true });
  }
});
