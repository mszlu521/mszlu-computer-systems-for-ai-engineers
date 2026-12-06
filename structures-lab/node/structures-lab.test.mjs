import assert from "node:assert/strict";
import test from "node:test";
import { BoundedQueue, StablePriorityQueue, balancedDelimiters, preorderIds, sortedCandidates, topK, topologicalOrder } from "./structures-lab.mjs";

test("long lived nonempty queue preserves FIFO and reuses slots", () => {
  const queue = new BoundedQueue(2);
  queue.enqueue("T-0"); queue.enqueue("T-1");
  for (let i=0; i<10000; i++) {
    assert.equal(queue.dequeue(), `T-${i}`);
    assert.equal(queue.enqueue(`T-${i+2}`), true);
    assert.equal(queue.size, 2);
  }
});

test("redaction dependency precedes drafting and cycle is rejected", () => {
  const nodes = ["ingest","retrieve","policy","draft","review","redact"];
  const edges = [["ingest","retrieve"],["retrieve","draft"],["policy","draft"],["draft","review"],["retrieve","redact"],["redact","draft"]];
  assert.deepEqual(topologicalOrder(nodes,edges), ["ingest","policy","retrieve","redact","draft","review"]);
  assert.throws(()=>topologicalOrder(nodes,[...edges,["draft","retrieve"]]), /contains a cycle/);
});

test("large synthetic TopK agrees with full sorting", () => {
  const items = Array.from({length:10000},(_,i)=>({id:`P-${String(i).padStart(5,"0")}`,score:(i*37)%101-50}));
  const ordered=sortedCandidates(items);
  for (const k of [0,1,5,10001]) assert.deepEqual(topK(items,k), ordered.slice(0,k));
  assert.deepEqual(topK(items,5).map(t=>t.id),["P-00030","P-00131","P-00232","P-00333","P-00434"]);
  assert.throws(()=>topK([{id:"P-A",score:1},{id:"P-A",score:2}],0),/duplicate candidate ID/);
});

test("bounded queue rejects overflow and preserves FIFO order", () => {
  const queue = new BoundedQueue(2);
  assert.equal(queue.enqueue("T-01"), true);
  assert.equal(queue.enqueue("T-02"), true);
  assert.equal(queue.enqueue("T-03"), false);
  assert.equal(queue.size, 2);
  assert.equal(queue.dequeue(), "T-01");
  assert.equal(queue.enqueue("T-03"), true);
  assert.deepEqual([queue.dequeue(), queue.dequeue()], ["T-02", "T-03"]);
  assert.equal(queue.dequeue(), null);
});

test("queue requires positive integer capacity", () => {
  assert.throws(() => new BoundedQueue(0), /capacity must be a positive integer/);
  assert.throws(() => new BoundedQueue(1.5), /capacity must be a positive integer/);
});

test("priority queue orders by descending score then ascending ID", () => {
  const queue = new StablePriorityQueue();
  for (const candidate of [{ id: "P-C", score: 4 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }]) queue.add(candidate);
  assert.deepEqual([queue.pop().id, queue.pop().id, queue.pop().id], ["P-A", "P-B", "P-C"]);
  assert.equal(queue.pop(), null);
});

test("priority queue rejects duplicate pending IDs without losing the original", () => {
  const queue = new StablePriorityQueue();
  queue.add({ id: "P-A", score: 7 });
  assert.throws(() => queue.add({ id: "P-A", score: 3 }), /duplicate candidate ID/);
  assert.deepEqual(queue.pop(), { id: "P-A", score: 7 });
});

test("priority queue owns candidate values across calls", () => {
  const queue = new StablePriorityQueue();
  const first = {id:"P-A",score:7};
  queue.add(first);
  queue.add({id:"P-B",score:4});
  first.id="P-X"; first.score=-100;
  const result=queue.pop();
  assert.deepEqual(result,{id:"P-A",score:7});
  assert.throws(()=>{result.score=-100;},TypeError);
  queue.add({id:"P-A",score:8});
  assert.equal(queue.pop().id,"P-A");
  assert.equal(queue.pop().id,"P-B");
});

test("priority queue rejects blank IDs and non-integer scores", () => {
  const queue = new StablePriorityQueue();
  assert.throws(() => queue.add({ id: "  ", score: 1 }), /non-blank ID and integer score/);
  assert.throws(() => queue.add({ id: "P-A", score: 1.5 }), /non-blank ID and integer score/);
  assert.equal(queue.size, 0);
});

test("topK is limited, deterministic, and validates the limit", () => {
  const candidates = [{ id: "P-C", score: 4 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }];
  assert.deepEqual(topK(candidates, 2).map((item) => item.id), ["P-A", "P-B"]);
  assert.deepEqual(topK(candidates, 0), []);
  assert.throws(() => topK(candidates, -1), /limit must be a non-negative integer/);
  assert.throws(() => topK(candidates, 1.5), /limit must be a non-negative integer/);
});

test("topK keeps the best tied candidates and validates discarded IDs", () => {
  const candidates = [{ id: "P-Z", score: 1 }, { id: "P-C", score: 7 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }, { id: "P-X", score: 2 }];
  assert.deepEqual(topK(candidates, 2).map((item) => item.id), ["P-A", "P-B"]);
  assert.throws(() => topK([{ id: "P-A", score: 10 }, { id: "P-A", score: 1 }], 1), /duplicate candidate ID/);
  assert.throws(() => topK([{ id: "P-A", score: 10 }, { id: " ", score: 1 }], 1), /non-blank ID/);
});

test("topK matches full sort across sizes and limits", () => {
  const candidates = Array.from({ length: 257 }, (_, index) => ({ id: `P-${String(index).padStart(3, "0")}`, score: (index * 37) % 11 - 5 }));
  const ordered = sortedCandidates(candidates);
  for (const limit of [0, 1, 2, 16, candidates.length, candidates.length + 5]) {
    assert.deepEqual(topK(candidates, limit), ordered.slice(0, limit));
  }
});

test("stack checks nested delimiters and rejects crossed pairs", () => {
  assert.equal(balancedDelimiters(["(", "[", "]", ")"]), true);
  assert.equal(balancedDelimiters(["(", "[", ")", "]"]), false);
  assert.equal(balancedDelimiters(["(", "["]), false);
  assert.throws(() => balancedDelimiters(["word"]), /unsupported delimiter/);
});

test("tree preorder rejects duplicate IDs and cycles", () => {
  const root = { id: "root", children: [{ id: "A", children: [{ id: "A-1", children: [] }] }, { id: "B", children: [] }] };
  assert.deepEqual(preorderIds(root), ["root", "A", "A-1", "B"]);
  assert.throws(() => preorderIds({ id: "root", children: [{ id: "A", children: [] }, { id: "A", children: [] }] }), /node appears more than once/);
  const cycle = { id: "loop", children: [] };
  cycle.children.push(cycle);
  assert.throws(() => preorderIds(cycle), /cycle detected/);
});

test("sorting uses the same order without mutating input", () => {
  const candidates = [{ id: "P-C", score: 4 }, { id: "P-B", score: 7 }, { id: "P-A", score: 7 }];
  assert.deepEqual(sortedCandidates(candidates).map((item) => item.id), ["P-A", "P-B", "P-C"]);
  assert.deepEqual(candidates.map((item) => item.id), ["P-C", "P-B", "P-A"]);
});

test("workflow dependencies have a valid deterministic order", () => {
  const nodes = ["ingest", "retrieve", "policy", "draft", "review"];
  const edges = [["ingest", "retrieve"], ["retrieve", "draft"], ["policy", "draft"], ["draft", "review"]];
  assert.deepEqual(topologicalOrder(nodes, edges), ["ingest", "policy", "retrieve", "draft", "review"]);
});

test("workflow dependencies reject invalid graphs", () => {
  assert.throws(() => topologicalOrder(["A", "A"], []), /duplicate node ID/);
  assert.throws(() => topologicalOrder(["A"], [["A", "B"]]), /unknown node/);
  assert.throws(() => topologicalOrder(["A", "B"], [["A", "B"], ["A", "B"]]), /duplicate dependency edge/);
  assert.throws(() => topologicalOrder(["A", "B", "C"], [["A", "B"], ["B", "C"], ["C", "A"]]), /contains a cycle/);
});
