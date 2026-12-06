import test from 'node:test';
import assert from 'node:assert/strict';
import { inspect } from './encoding-lab.mjs';

test('UTF-8 bytes, code points and native string length differ', () => {
  const result = inspect('中😀');
  assert.deepEqual(
    [result.utf8_bytes, result.utf8_hex, result.uint32_big_endian_hex, result.uint32_little_endian_hex, result.uint8_13_binary, result.int8_negative_13_hex, result.uint8_25_binary, result.int8_negative_25_hex, result.code_points, result.native_length],
    [7, 'E4B8ADF09F9880', '01020304', '04030201', '00001101', 'F3', '00011001', 'E7', 2, 3],
  );
});

test('binary floating point differs from integer minor-unit arithmetic', () => {
  const result = inspect('ticket');
  assert.notEqual(result.float_sum, 0.3);
  assert.equal(result.float_sum_bits, '3FD3333333333334');
  assert.equal(result.large_integer_sum_exact, '9007199254740993');
  assert.equal(result.binary64_collapses_adjacent_integers, true);
  assert.equal(result.minor_units, 30);
});

test('JSON numbers above the binary64 safe range can change an ID', () => {
  const parsed = JSON.parse('{"id":9007199254740993}');
  assert.equal(parsed.id, 9007199254740992);
  assert.equal(Number.isSafeInteger(parsed.id), false);
  const text = JSON.parse('{"id":"9007199254740993"}').id;
  assert.equal(text, '9007199254740993');
  assert.equal(BigInt(text), 9007199254740993n);
  assert.equal(Number(text), 9007199254740992);
});

test('a combined visible glyph can contain multiple code points', () => {
  assert.equal(inspect('e\u0301').code_points, 2);
  assert.equal(inspect('é').code_points, 1);
  assert.equal(inspect('e\u0301').utf8_bytes, 3);
  assert.notEqual('e\u0301', 'é');
});
