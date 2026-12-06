import test from 'node:test';
import assert from 'node:assert/strict';
import { run } from './memory-lab.mjs';

test('all access orders read the same values and working set', () => {
  const result = run(4096, 2);
  assert.equal(result.working_set_bytes, 4096 * 8);
  assert.deepEqual(new Set(result.results.map((item) => item.checksum)), new Set([(4096 * 4095) / 2]));
  assert.deepEqual(result.results.map((item) => item.pattern), ['sequential', 'interleaved', 'permuted']);
});

test('rejects sizes that cannot use the fixed step as a full permutation', () => {
  assert.throws(() => run(300, 1), /power of two/);
});

test('rejects an excessive number of rounds', () => {
  assert.throws(() => run(4096, 21), /rounds/);
});
