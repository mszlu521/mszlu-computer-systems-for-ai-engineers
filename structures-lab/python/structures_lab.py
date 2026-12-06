from dataclasses import dataclass
import heapq
from collections import deque


@dataclass(frozen=True)
class Candidate:
    id: str
    score: int


class _WorstFirst:
    def __init__(self, candidate):
        self.candidate = candidate

    def __lt__(self, other):
        left, right = self.candidate, other.candidate
        return left.score < right.score or (left.score == right.score and left.id > right.id)


@dataclass
class TreeNode:
    id: str
    children: list


class BoundedQueue:
    def __init__(self, capacity):
        if type(capacity) is not int or capacity < 1:
            raise ValueError("capacity must be a positive integer")
        self.capacity = capacity
        self._items = deque()

    def enqueue(self, item):
        if len(self._items) >= self.capacity:
            return False
        self._items.append(item)
        return True

    def dequeue(self):
        if not self._items:
            return None
        return self._items.popleft()

    def __len__(self):
        return len(self._items)


class StablePriorityQueue:
    def __init__(self):
        self._items = []
        self._ids = set()

    def add(self, candidate):
        if (not isinstance(candidate, Candidate) or not isinstance(candidate.id, str)
                or not candidate.id.strip() or type(candidate.score) is not int):
            raise ValueError("candidate requires a non-blank ID and integer score")
        if candidate.id in self._ids:
            raise ValueError(f"duplicate candidate ID: {candidate.id}")
        self._ids.add(candidate.id)
        heapq.heappush(self._items, (-candidate.score, candidate.id, candidate))

    def pop(self):
        if not self._items:
            return None
        _, _, candidate = heapq.heappop(self._items)
        self._ids.remove(candidate.id)
        return candidate

    def __len__(self):
        return len(self._items)


def top_k(candidates, limit):
    if type(limit) is not int or limit < 0:
        raise ValueError("limit must be a non-negative integer")
    seen = set()
    heap = []
    for candidate in candidates:
        if (not isinstance(candidate, Candidate) or not isinstance(candidate.id, str)
                or not candidate.id.strip() or type(candidate.score) is not int):
            raise ValueError("candidate requires a non-blank ID and integer score")
        if candidate.id in seen:
            raise ValueError(f"duplicate candidate ID: {candidate.id}")
        seen.add(candidate.id)
        if limit == 0:
            continue
        entry = _WorstFirst(candidate)
        if len(heap) < limit:
            heapq.heappush(heap, entry)
        elif candidate.score > heap[0].candidate.score or (
                candidate.score == heap[0].candidate.score and candidate.id < heap[0].candidate.id):
            heapq.heapreplace(heap, entry)
    return sorted((entry.candidate for entry in heap), key=lambda item: (-item.score, item.id))


def balanced_delimiters(tokens):
    closing_for = {"(": ")", "[": "]", "{": "}"}
    opening_for = {closing: opening for opening, closing in closing_for.items()}
    stack = []
    for token in tokens:
        if token in closing_for:
            stack.append(token)
        elif token in opening_for:
            if not stack or stack.pop() != opening_for[token]:
                return False
        else:
            raise ValueError(f"unsupported delimiter: {token}")
    return not stack


def preorder_ids(root):
    ordered = []
    active_objects = set()
    visited_objects = set()
    seen_ids = set()

    def visit(node):
        if not isinstance(node, TreeNode) or not isinstance(node.id, str) or not node.id.strip():
            raise ValueError("tree node requires a non-blank ID")
        identity = id(node)
        if identity in active_objects:
            raise ValueError(f"cycle detected at node: {node.id}")
        if identity in visited_objects or node.id in seen_ids:
            raise ValueError(f"node appears more than once: {node.id}")
        active_objects.add(identity)
        visited_objects.add(identity)
        seen_ids.add(node.id)
        ordered.append(node.id)
        for child in node.children:
            visit(child)
        active_objects.remove(identity)

    visit(root)
    return ordered


def topological_order(nodes, edges):
    if not isinstance(nodes, (list, tuple)) or not isinstance(edges, (list, tuple)):
        raise ValueError("nodes and edges must be lists or tuples")
    adjacency = {}
    indegree = {}
    for node in nodes:
        if not isinstance(node, str) or not node.strip():
            raise ValueError("node ID must not be blank")
        if node in indegree:
            raise ValueError(f"duplicate node ID: {node}")
        adjacency[node] = []
        indegree[node] = 0
    seen_edges = set()
    for edge in edges:
        if not isinstance(edge, (list, tuple)) or len(edge) != 2:
            raise ValueError("each edge must contain prerequisite and dependent IDs")
        prerequisite, dependent = edge
        if prerequisite not in indegree or dependent not in indegree:
            raise ValueError("edge references an unknown node")
        if (prerequisite, dependent) in seen_edges:
            raise ValueError("duplicate dependency edge")
        seen_edges.add((prerequisite, dependent))
        adjacency[prerequisite].append(dependent)
        indegree[dependent] += 1
    ready = [node for node in nodes if indegree[node] == 0]
    result = []
    cursor = 0
    while cursor < len(ready):
        node = ready[cursor]
        cursor += 1
        result.append(node)
        for dependent in adjacency[node]:
            indegree[dependent] -= 1
            if indegree[dependent] == 0:
                ready.append(dependent)
    if len(result) != len(nodes):
        raise ValueError("dependency graph contains a cycle")
    return result


def sorted_candidates(candidates):
    ids = set()
    for candidate in candidates:
        if (not isinstance(candidate, Candidate) or not isinstance(candidate.id, str)
                or not candidate.id.strip() or type(candidate.score) is not int):
            raise ValueError("candidate requires a non-blank ID and integer score")
        if candidate.id in ids:
            raise ValueError(f"duplicate candidate ID: {candidate.id}")
        ids.add(candidate.id)
    return sorted(candidates, key=lambda candidate: (-candidate.score, candidate.id))


def main():
    waiting = BoundedQueue(2)
    print(f"enqueue T-01: {str(waiting.enqueue('T-01')).lower()}")
    print(f"enqueue T-02: {str(waiting.enqueue('T-02')).lower()}")
    print(f"enqueue T-03: {str(waiting.enqueue('T-03')).lower()}")
    print(f"dequeue: {waiting.dequeue()}")

    candidates = [Candidate("P-C", 4), Candidate("P-B", 7), Candidate("P-A", 7)]
    print("top-2:", ", ".join(item.id for item in top_k(candidates, 2)))
    print("sorted:", ", ".join(item.id for item in sorted_candidates(candidates)))
    print("nested delimiters:", str(balanced_delimiters(["(", "[", "]", ")"])).lower())
    tree = TreeNode("root", [TreeNode("A", [TreeNode("A-1", [])]), TreeNode("B", [])])
    print("tree preorder:", ", ".join(preorder_ids(tree)))
    nodes = ["ingest", "retrieve", "policy", "draft", "review"]
    edges = [("ingest", "retrieve"), ("retrieve", "draft"), ("policy", "draft"), ("draft", "review")]
    print("workflow order:", ", ".join(topological_order(nodes, edges)))


if __name__ == "__main__":
    main()
