import { readFile, writeFile } from "node:fs/promises";
import { resolve } from "node:path";
import { pathToFileURL } from "node:url";

export async function run(statePath) {
  const absolutePath = resolve(statePath);
  let persisted = 0;
  try {
    const content = (await readFile(absolutePath, "utf8")).trim();
    if (!/^\d+$/.test(content)) throw new Error("state file must contain a non-negative integer");
    persisted = Number(content);
    if (!Number.isSafeInteger(persisted) || persisted >= 2147483646) {
      throw new Error("state file integer is outside the supported range");
    }
  } catch (error) {
    if (error.code !== "ENOENT") throw error;
  }

  let memoryCounter = 0;
  memoryCounter += 1;
  persisted += 1;
  await writeFile(absolutePath, `${persisted}\n`, "utf8");
  return {
    process_id: process.pid,
    working_directory: process.cwd(),
    state_path: absolutePath,
    memory_counter: memoryCounter,
    persisted_counter: persisted,
  };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const statePath = process.argv[2] ?? "state.txt";
  run(statePath).then((result) => process.stdout.write(`${JSON.stringify(result)}\n`)).catch((error) => {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  });
}
