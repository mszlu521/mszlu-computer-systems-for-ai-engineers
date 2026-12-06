import assert from "node:assert/strict";
import test from "node:test";
import { TicketStore, buildIndex, buildRecords, findIndexed, findLinear } from "./lookup-lab.mjs";

test("store mutations preserve order/index and rejected state", () => {
  const store = new TicketStore([{id:"T-01",status:"open"},{id:"T-02",status:"open"}]);
  store.add({id:"T-03",status:"open"});
  const before = store.snapshot();
  for (const bad of [{id:"T-02",status:"closed"},{id:" ",status:"open"},{id:"T-04",status:"invalid"}]) {
    assert.throws(() => store.add(bad));
    assert.deepEqual(store.snapshot(), before);
  }
  assert.throws(() => store.update({id:"T-02",status:"invalid"}));
  assert.throws(() => store.update({id:"T-99",status:"closed"}));
  assert.deepEqual(store.snapshot(), before);
  store.update({id:"T-02",status:"closed"});
  assert.deepEqual(store.find("T-02"), {id:"T-02",status:"closed"});
  assert.equal(store.delete("T-02"), true);
  assert.equal(store.find("T-02"), null);
  const after = store.snapshot();
  assert.equal(store.delete("T-99"), false);
  assert.deepEqual(store.snapshot(), after);
  store.add({id:"T-02",status:"open"});
  assert.deepEqual(store.snapshot().map(t=>t.id), ["T-01","T-03","T-02"]);
  for (const ticket of store.snapshot()) assert.deepEqual(store.find(ticket.id), ticket);
  assert.deepEqual(before.map(t=>t.status), ["open","open","open"]);
});

test("store owns its data instead of leaking mutable input/output", () => {
  const ticket = {id:"T-01",status:"open"};
  const items = [ticket];
  const store = new TicketStore(items);
  ticket.status = "closed";
  items.length = 0;
  store.snapshot().length = 0;
  assert.deepEqual(store.snapshot(), [{id:"T-01",status:"open"}]);
  assert.throws(() => { store.find("T-01").status = "closed"; }, TypeError);
  assert.throws(() => new TicketStore([{id:"T-01",status:"open"},{id:"T-01",status:"closed"}]), /duplicate ticket ID/);
});

test("linear scan counts first, middle, last, and missing targets", () => {
  const { records } = buildRecords(1000);
  assert.equal(findLinear(records, "T-00000").checks, 1);
  assert.equal(findLinear(records, "T-00500").checks, 501);
  assert.equal(findLinear(records, "T-00999").checks, 1000);
  assert.deepEqual(findLinear(records, "T-MISSING"), { record: null, checks: 1000 });
});

test("map lookup returns the same record and counts one lookup", () => {
  const { records, byId } = buildRecords(1000);
  assert.equal(findIndexed(byId, "T-00500").record, records[500]);
  assert.equal(findIndexed(byId, "T-00500").lookups, 1);
  assert.deepEqual(findIndexed(byId, "T-MISSING"), { record: null, lookups: 1 });
});

test("index rejects duplicate IDs", () => {
  assert.throws(() => buildIndex([{ id: "T-1" }, { id: "T-1" }]), /duplicate ticket ID/);
});
