import { pathToFileURL } from "node:url";

export class BoundedQueue {
  #items = [];
  #head = 0;

  constructor(capacity) {
    if (!Number.isInteger(capacity) || capacity < 1) throw new RangeError("capacity must be a positive integer");
    this.capacity = capacity;
  }

  enqueue(item) {
    if (this.size >= this.capacity) return false;
    this.#items.push(item);
    return true;
  }

  dequeue() {
    if (this.#head === this.#items.length) return null;
    const item = this.#items[this.#head];
    this.#items[this.#head] = undefined;
    this.#head += 1;
    if (this.#head === this.#items.length) {
      this.#items = [];
      this.#head = 0;
    } else if (this.#head >= 32 && this.#head * 2 >= this.#items.length) {
      this.#items = this.#items.slice(this.#head);
      this.#head = 0;
    }
    return item;
  }

  get size() {
    return this.#items.length - this.#head;
  }
}

function before(left, right) {
  return left.score > right.score || (left.score === right.score && left.id < right.id);
}

export class StablePriorityQueue {
  #items = [];
  #ids = new Set();

  add(candidate) {
    if (!candidate || typeof candidate.id !== "string" || !candidate.id.trim() || !Number.isSafeInteger(candidate.score)) {
      throw new TypeError("candidate requires a non-blank ID and integer score");
    }
    if (this.#ids.has(candidate.id)) throw new Error(`duplicate candidate ID: ${candidate.id}`);
    const copy = Object.freeze({id: candidate.id, score: candidate.score});
    this.#ids.add(copy.id);
    this.#items.push(copy);
    let index = this.#items.length - 1;
    while (index > 0) {
      const parent = Math.floor((index - 1) / 2);
      if (!before(this.#items[index], this.#items[parent])) break;
      [this.#items[index], this.#items[parent]] = [this.#items[parent], this.#items[index]];
      index = parent;
    }
  }

  pop() {
    if (this.#items.length === 0) return null;
    const first = this.#items[0];
    const last = this.#items.pop();
    this.#ids.delete(first.id);
    if (this.#items.length > 0) {
      this.#items[0] = last;
      let index = 0;
      while (true) {
        const left = index * 2 + 1;
        const right = left + 1;
        let best = index;
        if (left < this.#items.length && before(this.#items[left], this.#items[best])) best = left;
        if (right < this.#items.length && before(this.#items[right], this.#items[best])) best = right;
        if (best === index) break;
        [this.#items[index], this.#items[best]] = [this.#items[best], this.#items[index]];
        index = best;
      }
    }
    return first;
  }

  get size() {
    return this.#items.length;
  }
}

export function topK(candidates, limit) {
  if (!Number.isInteger(limit) || limit < 0) throw new RangeError("limit must be a non-negative integer");
  const seen = new Set();
  const heap = [];
  const worse = (left, right) => left.score < right.score || (left.score === right.score && left.id > right.id);
  const better = (left, right) => before(left, right);
  const siftDown = (index) => {
    while (true) {
      const left = index * 2 + 1;
      const right = left + 1;
      let worst = index;
      if (left < heap.length && worse(heap[left], heap[worst])) worst = left;
      if (right < heap.length && worse(heap[right], heap[worst])) worst = right;
      if (worst === index) return;
      [heap[index], heap[worst]] = [heap[worst], heap[index]];
      index = worst;
    }
  };
  for (const candidate of candidates) {
    if (!candidate || typeof candidate.id !== "string" || !candidate.id.trim() || !Number.isSafeInteger(candidate.score)) {
      throw new TypeError("candidate requires a non-blank ID and integer score");
    }
    if (seen.has(candidate.id)) throw new Error(`duplicate candidate ID: ${candidate.id}`);
    seen.add(candidate.id);
    if (limit === 0) continue;
    if (heap.length < limit) {
      heap.push(candidate);
      let index = heap.length - 1;
      while (index > 0) {
        const parent = Math.floor((index - 1) / 2);
        if (!worse(heap[index], heap[parent])) break;
        [heap[index], heap[parent]] = [heap[parent], heap[index]];
        index = parent;
      }
    } else if (better(candidate, heap[0])) {
      heap[0] = candidate;
      siftDown(0);
    }
  }
  return heap.sort((left, right) => before(left, right) ? -1 : before(right, left) ? 1 : 0);
}

export function balancedDelimiters(tokens) {
  const closingFor = new Map([["(", ")"], ["[", "]"], ["{", "}"]]);
  const openingFor = new Map([...closingFor].map(([opening, closing]) => [closing, opening]));
  const stack = [];
  for (const token of tokens) {
    if (closingFor.has(token)) stack.push(token);
    else if (openingFor.has(token)) {
      if (stack.length === 0 || stack.pop() !== openingFor.get(token)) return false;
    } else throw new TypeError(`unsupported delimiter: ${token}`);
  }
  return stack.length === 0;
}

export function preorderIds(root) {
  const ordered = [];
  const active = new Set();
  const visited = new Set();
  const ids = new Set();
  function visit(node) {
    if (!node || typeof node.id !== "string" || !node.id.trim() || !Array.isArray(node.children)) {
      throw new TypeError("tree node requires a non-blank ID and children array");
    }
    if (active.has(node)) throw new Error(`cycle detected at node: ${node.id}`);
    if (visited.has(node) || ids.has(node.id)) throw new Error(`node appears more than once: ${node.id}`);
    active.add(node);
    visited.add(node);
    ids.add(node.id);
    ordered.push(node.id);
    for (const child of node.children) visit(child);
    active.delete(node);
  }
  visit(root);
  return ordered;
}

export function topologicalOrder(nodes, edges) {
  if (!Array.isArray(nodes) || !Array.isArray(edges)) throw new TypeError("nodes and edges must be arrays");
  const adjacency = new Map();
  const indegree = new Map();
  for (const node of nodes) {
    if (typeof node !== "string" || !node.trim()) throw new TypeError("node ID must not be blank");
    if (indegree.has(node)) throw new Error(`duplicate node ID: ${node}`);
    adjacency.set(node, []);
    indegree.set(node, 0);
  }
  const seenEdges = new Set();
  for (const edge of edges) {
    if (!Array.isArray(edge) || edge.length !== 2 || typeof edge[0] !== "string" || typeof edge[1] !== "string") {
      throw new TypeError("each edge must contain prerequisite and dependent IDs");
    }
    const [prerequisite, dependent] = edge;
    if (!indegree.has(prerequisite) || !indegree.has(dependent)) throw new Error("edge references an unknown node");
    const key = JSON.stringify(edge);
    if (seenEdges.has(key)) throw new Error("duplicate dependency edge");
    seenEdges.add(key);
    adjacency.get(prerequisite).push(dependent);
    indegree.set(dependent, indegree.get(dependent) + 1);
  }
  const ready = nodes.filter((node) => indegree.get(node) === 0);
  const result = [];
  for (let cursor = 0; cursor < ready.length; cursor += 1) {
    const node = ready[cursor];
    result.push(node);
    for (const dependent of adjacency.get(node)) {
      const remaining = indegree.get(dependent) - 1;
      indegree.set(dependent, remaining);
      if (remaining === 0) ready.push(dependent);
    }
  }
  if (result.length !== nodes.length) throw new Error("dependency graph contains a cycle");
  return result;
}

export function sortedCandidates(candidates) {
  const ids = new Set();
  for (const candidate of candidates) {
    if (!candidate || typeof candidate.id !== "string" || !candidate.id.trim() || !Number.isSafeInteger(candidate.score)) {
      throw new TypeError("candidate requires a non-blank ID and integer score");
    }
    if (ids.has(candidate.id)) throw new Error(`duplicate candidate ID: ${candidate.id}`);
    ids.add(candidate.id);
  }
  return [...candidates].sort((left, right) => {
    if (left.score !== right.score) return left.score > right.score ? -1 : 1;
    return left.id === right.id ? 0 : left.id < right.id ? -1 : 1;
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const waiting = new BoundedQueue(2);
  console.log(`enqueue T-01: ${waiting.enqueue("T-01")}`);
  console.log(`enqueue T-02: ${waiting.enqueue("T-02")}`);
  console.log(`enqueue T-03: ${waiting.enqueue("T-03")}`);
  console.log(`dequeue: ${waiting.dequeue()}`);
  console.log(`top-2: ${topK([{ id: "P-C", score: 4 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }], 2).map((item) => item.id).join(", ")}`);
  const candidates = [{ id: "P-C", score: 4 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }];
  console.log(`sorted: ${sortedCandidates(candidates).map((item) => item.id).join(", ")}`);
  console.log(`nested delimiters: ${balancedDelimiters(["(", "[", "]", ")"])}`);
  const tree = { id: "root", children: [{ id: "A", children: [{ id: "A-1", children: [] }] }, { id: "B", children: [] }] };
  console.log(`tree preorder: ${preorderIds(tree).join(", ")}`);
  const nodes = ["ingest", "retrieve", "policy", "draft", "review"];
  const edges = [["ingest", "retrieve"], ["retrieve", "draft"], ["policy", "draft"], ["draft", "review"]];
  console.log(`workflow order: ${topologicalOrder(nodes, edges).join(", ")}`);
}

