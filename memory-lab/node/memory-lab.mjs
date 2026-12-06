import { performance } from 'node:perf_hooks';
import { pathToFileURL } from 'node:url';
import { resolve } from 'node:path';

const MEASURED_SCANS = 32;

function parseArgs(argv) {
  let size = 262144;
  let rounds = 5;
  for (let i = 0; i < argv.length; i += 2) {
    const key = argv[i];
    const value = Number(argv[i + 1]);
    if (!Number.isSafeInteger(value)) throw new Error(`invalid value for ${key}`);
    if (key === '--size') size = value;
    else if (key === '--rounds') rounds = value;
    else throw new Error(`unknown option ${key}`);
  }
  if (size < 256 || size > 4194304 || (size & (size - 1)) !== 0 || size % 8 !== 0) {
    throw new Error('size must be a power of two between 256 and 4194304');
  }
  if (rounds < 1 || rounds > 20) throw new Error('rounds must be between 1 and 20');
  return { size, rounds };
}

function sumSequential(values) {
  let total = 0;
  for (let i = 0; i < values.length; i += 1) total += values[i];
  return total;
}

function sumInterleaved(values) {
  let total = 0;
  for (let offset = 0; offset < 8; offset += 1) {
    for (let chunk = 0; chunk < values.length / 8; chunk += 1) total += values[chunk * 8 + offset];
  }
  return total;
}

function sumPermuted(values) {
  let total = 0;
  let index = 0;
  const step = values.length / 2 + 1;
  for (let i = 0; i < values.length; i += 1) {
    total += values[index];
    index = (index + step) & (values.length - 1);
  }
  return total;
}

export function run(size = 262144, rounds = 5) {
  parseArgs(['--size', String(size), '--rounds', String(rounds)]);
  const values = new Float64Array(size);
  for (let i = 0; i < size; i += 1) values[i] = i;
  const expected = (size * (size - 1)) / 2;
  const patterns = [
    ['sequential', sumSequential],
    ['interleaved', sumInterleaved],
    ['permuted', sumPermuted],
  ];
  const results = patterns.map(([pattern, scan]) => {
    const timings = [];
    scan(values);
    let checksum = 0;
    for (let round = 0; round < rounds; round += 1) {
      const started = performance.now();
      for (let repetition = 0; repetition < MEASURED_SCANS; repetition += 1) checksum = scan(values);
      timings.push(((performance.now() - started) * 1e6) / MEASURED_SCANS);
    }
    if (checksum !== expected) throw new Error(`checksum mismatch for ${pattern}`);
    timings.sort((left, right) => left - right);
    return { pattern, median_ns: Math.round(timings[Math.floor(timings.length / 2)]), checksum };
  });
  return { elements: size, working_set_bytes: values.byteLength, rounds, results };
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  try {
    const options = parseArgs(process.argv.slice(2));
    console.log(JSON.stringify(run(options.size, options.rounds)));
  } catch (error) {
    console.error(error.message);
    process.exitCode = 2;
  }
}
