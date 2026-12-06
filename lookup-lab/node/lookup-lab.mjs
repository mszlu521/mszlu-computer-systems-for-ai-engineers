export class TicketStore {
  #items;
  #byId;
  constructor(tickets = []) { this.#commit(tickets); }
  #commit(tickets) {
    const items = [];
    const index = new Map();
    for (const ticket of tickets) {
      if (!ticket || typeof ticket.id !== "string" || !ticket.id.trim()
          || !["open", "closed"].includes(ticket.status)) {
        throw new Error("ticket needs a non-blank ID and open/closed status");
      }
      if (index.has(ticket.id)) throw new Error(`duplicate ticket ID: ${ticket.id}`);
      const copy = Object.freeze({ id: ticket.id, status: ticket.status });
      items.push(copy);
      index.set(copy.id, copy);
    }
    this.#items = Object.freeze(items);
    this.#byId = index;
  }
  snapshot() { return [...this.#items]; }
  find(id) { return this.#byId.get(id) ?? null; }
  add(ticket) { this.#commit([...this.#items, ticket]); }
  update(ticket) {
    if (!ticket || !this.#byId.has(ticket.id)) throw new Error("unknown ticket ID");
    this.#commit(this.#items.map((old) => old.id === ticket.id ? ticket : old));
  }
  delete(id) {
    if (!this.#byId.has(id)) return false;
    this.#commit(this.#items.filter((old) => old.id !== id));
    return true;
  }
}

export function buildRecords(size) {
  const records = Array.from({ length: size }, (_, index) => ({ id: `T-${String(index).padStart(5, "0")}` }));
  return { records, byId: buildIndex(records) };
}

export function buildIndex(records) {
  const byId = new Map();
  for (const record of records) {
    if (byId.has(record.id)) throw new Error(`duplicate ticket ID: ${record.id}`);
    byId.set(record.id, record);
  }
  return byId;
}

export function findLinear(records, target) {
  for (let index = 0; index < records.length; index += 1) {
    if (records[index].id === target) return { record: records[index], checks: index + 1 };
  }
  return { record: null, checks: records.length };
}

export function findIndexed(byId, target) {
  return { record: byId.get(target) ?? null, lookups: 1 };
}

export function report(size) {
  const { records, byId } = buildRecords(size);
  const targets = {
    first: records[0].id,
    middle: records[Math.floor(size / 2)].id,
    last: records.at(-1).id,
    missing: "T-MISSING",
  };
  return Object.entries(targets).map(([query, target]) => ({
    size,
    query,
    list_checks: findLinear(records, target).checks,
    map_lookups: findIndexed(byId, target).lookups,
  }));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  for (const size of [10, 100, 1000, 10000]) {
    for (const result of report(size)) process.stdout.write(`${JSON.stringify(result)}\n`);
  }
}

import { pathToFileURL } from "node:url";

