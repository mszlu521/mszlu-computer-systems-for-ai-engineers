import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { createServer } from "node:http";
import { createHandler } from "./server.mjs";

let server;
let baseURL;

before(async () => {
  server = createServer(createHandler());
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  baseURL = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  await new Promise((resolve, reject) => server.close((error) => error ? reject(error) : resolve()));
});

test("health returns 200 and the expected body", async () => {
  const response = await fetch(`${baseURL}/health`);
  assert.equal(response.status, 200);
  assert.equal(await response.text(), "local-ok\n");
});

test("unknown paths return 404", async () => {
  const response = await fetch(`${baseURL}/missing`);
  assert.equal(response.status, 404);
  assert.equal(await response.text(), "not found\n");
});

test("client timeout does not cancel the demonstration handler", async () => {
  let markSlowFinished;
  const slowFinished = new Promise((resolve) => { markSlowFinished = resolve; });
  const observedServer = createServer(createHandler({ onSlowFinished: markSlowFinished }));
  await new Promise((resolve) => observedServer.listen(0, "127.0.0.1", resolve));
  const observedURL = `http://127.0.0.1:${observedServer.address().port}`;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 100);
  try {
    await assert.rejects(fetch(`${observedURL}/slow`, { signal: controller.signal }), { name: "AbortError" });
    clearTimeout(timer);
    await Promise.race([slowFinished, new Promise((_, reject) => setTimeout(() => reject(new Error("handler did not finish")), 2000))]);
    const health = await fetch(`${observedURL}/health`);
    assert.equal(health.status, 200);
    assert.equal(await health.text(), "local-ok\n");
  } finally {
    clearTimeout(timer);
    await new Promise((resolve, reject) => observedServer.close((error) => error ? reject(error) : resolve()));
  }
});
