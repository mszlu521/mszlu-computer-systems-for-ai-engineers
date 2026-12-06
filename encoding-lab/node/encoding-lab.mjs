import { readFile } from 'node:fs/promises';
import { pathToFileURL } from 'node:url';

export function inspect(text) {
  const encodedNumber = new ArrayBuffer(4);
  const dataView = new DataView(encodedNumber);
  dataView.setUint32(0, 0x01020304, false);
  const bigEndianHex = Buffer.from(encodedNumber).toString('hex').toUpperCase();
  dataView.setUint32(0, 0x01020304, true);
  const littleEndianHex = Buffer.from(encodedNumber).toString('hex').toUpperCase();
  const signedByte = new ArrayBuffer(1);
  const signedByteView = new DataView(signedByte);
  signedByteView.setInt8(0, -13);
  const secondSignedByte = new ArrayBuffer(1);
  const secondSignedByteView = new DataView(secondSignedByte);
  secondSignedByteView.setInt8(0, -25);
  const floatSum = 0.1 + 0.2;
  const encodedFloat = new ArrayBuffer(8);
  new DataView(encodedFloat).setFloat64(0, floatSum, false);
  const largeInteger = 2n ** 53n;
  return {
    utf8_bytes: Buffer.byteLength(text, 'utf8'),
    utf8_hex: Buffer.from(text, 'utf8').toString('hex').toUpperCase(),
    uint32_big_endian_hex: bigEndianHex,
    uint32_little_endian_hex: littleEndianHex,
    uint8_13_binary: (13).toString(2).padStart(8, '0'),
    int8_negative_13_hex: signedByteView.getUint8(0).toString(16).padStart(2, '0').toUpperCase(),
    uint8_25_binary: (25).toString(2).padStart(8, '0'),
    int8_negative_25_hex: secondSignedByteView.getUint8(0).toString(16).padStart(2, '0').toUpperCase(),
    code_points: Array.from(text).length,
    native_length: text.length,
    float_sum: floatSum,
    float_sum_bits: new DataView(encodedFloat).getBigUint64(0, false).toString(16).padStart(16, '0').toUpperCase(),
    large_integer_sum_exact: String(largeInteger + 1n),
    binary64_collapses_adjacent_integers: Number(largeInteger) === Number(largeInteger + 1n),
    minor_units: 10 + 20,
  };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const text = process.argv[2]
    ? (await readFile(process.argv[2], 'utf8')).trim()
    : '中😀';
  console.log(JSON.stringify(inspect(text), null, 2));
}
