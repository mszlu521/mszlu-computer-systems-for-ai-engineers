import assert from "node:assert/strict";
import net from "node:net";
import test from "node:test";
import { performance } from "node:perf_hooks";
import { createFrame, parseFrame, startTcpServer, MAX_FRAME_BYTES } from "./tcp-server.mjs";

function exchange(server, chunks) {
  return new Promise((resolve, reject) => {
    const address = server.address();
    const client = net.createConnection(address.port, "127.0.0.1");
    const response = [];
    client.on("connect", () => chunks.forEach((chunk) => client.write(chunk)));
    client.on("data", (chunk) => response.push(chunk));
    client.on("end", () => resolve(Buffer.concat(response)));
    client.on("error", reject);
  });
}

test("frame header counts UTF-8 bytes and uses big-endian order", () => {
  const frame = createFrame("工单😀");
  assert.equal(frame.readUInt32BE(0), Buffer.byteLength("工单😀", "utf8"));
  assert.equal(parseFrame(frame), "工单😀");
});

test("frame parser rejects malformed lengths, invalid UTF-8, and incomplete frames", () => {
  assert.throws(() => parseFrame(Buffer.alloc(3)), /header/);
  const zero = Buffer.alloc(4);
  assert.throws(() => parseFrame(zero), /length/);
  const large = Buffer.alloc(4);
  large.writeUInt32BE(MAX_FRAME_BYTES + 1);
  assert.throws(() => parseFrame(large), /length/);
  assert.throws(() => parseFrame(Buffer.from([0, 0, 0, 1, 0xff])), /UTF-8/);
  assert.throws(() => parseFrame(Buffer.from([0, 0, 0, 2, 0x61])), /does not match/);
});

test("loopback server handles fragmented TCP writes and echoes one frame", async () => {
  const server = startTcpServer(0);
  await new Promise((resolve) => server.once("listening", resolve));
  try {
    const frame = createFrame("case-42");
    const response = await exchange(server, [...frame].map((byte) => Buffer.from([byte])));
    assert.equal(parseFrame(response), "case-42");
  } finally {
    await new Promise((resolve, reject) => server.close((error) => error ? reject(error) : resolve()));
  }
});

test("trickling bytes do not renew the total frame read deadline", async () => {
  const server = startTcpServer(0);
  await new Promise((resolve) => server.once("listening", resolve));
  const client = net.createConnection(server.address().port, "127.0.0.1");
  let interval;
  let watchdog;
  const started = performance.now();
  try {
    await new Promise((resolve, reject) => {
      watchdog = setTimeout(() => reject(new Error("total deadline was renewed by incoming bytes")), 3500);
      client.on("error", (error) => {
        if (!["ECONNRESET", "EPIPE"].includes(error.code)) reject(error);
      });
      client.on("close", resolve);
      client.on("connect", () => {
        client.write(Buffer.from([0, 0, 0, 100]));
        interval = setInterval(() => client.write(Buffer.from("x")), 400);
      });
    });
    assert.ok(performance.now() - started >= 1700, "server should wait for its read deadline");
    assert.ok(performance.now() - started < 3500, "trickle must not keep the connection alive");
  } finally {
    clearInterval(interval);
    clearTimeout(watchdog);
    client.destroy();
    await new Promise((resolve) => server.close(resolve));
  }
});
