import unittest

from structures_lab import BoundedQueue, Candidate, StablePriorityQueue, TreeNode, balanced_delimiters, preorder_ids, sorted_candidates, top_k, topological_order


class StructuresLabTest(unittest.TestCase):
    def test_long_lived_nonempty_queue_and_redaction_dependency(self):
        queue = BoundedQueue(2)
        queue.enqueue("T-0")
        queue.enqueue("T-1")
        for i in range(10000):
            self.assertEqual(queue.dequeue(), f"T-{i}")
            self.assertTrue(queue.enqueue(f"T-{i+2}"))
            self.assertEqual(len(queue), 2)
        nodes = ["ingest", "retrieve", "policy", "draft", "review", "redact"]
        edges = [("ingest", "retrieve"), ("retrieve", "draft"), ("policy", "draft"), ("draft", "review"), ("retrieve", "redact"), ("redact", "draft")]
        self.assertEqual(topological_order(nodes, edges), ["ingest", "policy", "retrieve", "redact", "draft", "review"])
        with self.assertRaisesRegex(ValueError, "contains a cycle"):
            topological_order(nodes, edges + [("draft", "retrieve")])

    def test_top_k_large_synthetic_input_matches_full_sort(self):
        items = [Candidate(f"P-{i:05d}", (i*37)%101-50) for i in range(10000)]
        ordered = sorted_candidates(items)
        for k in (0, 1, 5, 10001):
            self.assertEqual(top_k(items, k), ordered[:k])
        self.assertEqual([t.id for t in top_k(items, 5)], ["P-00030", "P-00131", "P-00232", "P-00333", "P-00434"])
        with self.assertRaisesRegex(ValueError, "duplicate candidate ID"):
            top_k([Candidate("P-A", 1), Candidate("P-A", 2)], 0)

    def test_bounded_queue_rejects_full_enqueue_without_losing_fifo_order(self):
        queue = BoundedQueue(2)
        self.assertTrue(queue.enqueue("T-01"))
        self.assertTrue(queue.enqueue("T-02"))
        self.assertFalse(queue.enqueue("T-03"))
        self.assertEqual(len(queue), 2)
        self.assertEqual(queue.dequeue(), "T-01")
        self.assertTrue(queue.enqueue("T-03"))
        self.assertEqual([queue.dequeue(), queue.dequeue()], ["T-02", "T-03"])
        self.assertIsNone(queue.dequeue())

    def test_queue_requires_positive_capacity(self):
        with self.assertRaisesRegex(ValueError, "capacity must be a positive integer"):
            BoundedQueue(0)
        with self.assertRaisesRegex(ValueError, "capacity must be a positive integer"):
            BoundedQueue(1.5)

    def test_priority_queue_orders_high_score_then_id(self):
        queue = StablePriorityQueue()
        for item in (Candidate("P-C", 4), Candidate("P-B", 7), Candidate("P-A", 7)):
            queue.add(item)
        self.assertEqual([queue.pop().id, queue.pop().id, queue.pop().id], ["P-A", "P-B", "P-C"])
        self.assertIsNone(queue.pop())

    def test_priority_queue_rejects_duplicate_pending_id(self):
        queue = StablePriorityQueue()
        queue.add(Candidate("P-A", 7))
        with self.assertRaisesRegex(ValueError, "duplicate candidate ID"):
            queue.add(Candidate("P-A", 3))
        self.assertEqual(queue.pop(), Candidate("P-A", 7))

    def test_priority_queue_rejects_invalid_candidate(self):
        queue = StablePriorityQueue()
        for candidate in (Candidate("  ", 1), Candidate("P-A", 1.5)):
            with self.assertRaisesRegex(ValueError, "non-blank ID and integer score"):
                queue.add(candidate)
        self.assertEqual(len(queue), 0)

    def test_top_k_is_bounded_and_deterministic(self):
        candidates = [Candidate("P-C", 4), Candidate("P-B", 7), Candidate("P-A", 7)]
        self.assertEqual([item.id for item in top_k(candidates, 2)], ["P-A", "P-B"])
        self.assertEqual(len(top_k(candidates, 0)), 0)
        with self.assertRaisesRegex(ValueError, "limit must be a non-negative integer"):
            top_k(candidates, -1)
        with self.assertRaisesRegex(ValueError, "limit must be a non-negative integer"):
            top_k(candidates, 1.5)

    def test_top_k_keeps_best_ties_and_validates_discarded_candidates(self):
        candidates = [Candidate("P-Z", 1), Candidate("P-C", 7), Candidate("P-B", 7), Candidate("P-A", 7), Candidate("P-X", 2)]
        self.assertEqual([item.id for item in top_k(candidates, 2)], ["P-A", "P-B"])
        with self.assertRaisesRegex(ValueError, "duplicate candidate ID"):
            top_k([Candidate("P-A", 10), Candidate("P-A", 1)], 1)
        with self.assertRaisesRegex(ValueError, "non-blank ID"):
            top_k([Candidate("P-A", 10), Candidate("  ", 1)], 1)

    def test_top_k_matches_full_sort_across_limits(self):
        candidates = [Candidate(f"P-{index:03d}", (index * 37) % 11 - 5) for index in range(257)]
        ordered = sorted_candidates(candidates)
        for limit in (0, 1, 2, 16, len(candidates), len(candidates) + 5):
            self.assertEqual(top_k(candidates, limit), ordered[:limit])

    def test_stack_checks_nested_delimiters_and_rejects_crossed_pairs(self):
        self.assertTrue(balanced_delimiters(["(", "[", "]", ")"]))
        self.assertFalse(balanced_delimiters(["(", "[", ")", "]"]))
        self.assertFalse(balanced_delimiters(["(", "["]))
        with self.assertRaisesRegex(ValueError, "unsupported delimiter"):
            balanced_delimiters(["word"])

    def test_tree_preorder_and_duplicate_or_cycle_rejection(self):
        root = TreeNode("root", [TreeNode("A", [TreeNode("A-1", [])]), TreeNode("B", [])])
        self.assertEqual(preorder_ids(root), ["root", "A", "A-1", "B"])
        duplicate = TreeNode("root", [TreeNode("A", []), TreeNode("A", [])])
        with self.assertRaisesRegex(ValueError, "node appears more than once"):
            preorder_ids(duplicate)
        cycle = TreeNode("loop", [])
        cycle.children.append(cycle)
        with self.assertRaisesRegex(ValueError, "cycle detected"):
            preorder_ids(cycle)

    def test_sorting_uses_the_same_order_without_mutating_input(self):
        candidates = [Candidate("P-C", 4), Candidate("P-B", 7), Candidate("P-A", 7)]
        self.assertEqual([item.id for item in sorted_candidates(candidates)], ["P-A", "P-B", "P-C"])
        self.assertEqual([item.id for item in candidates], ["P-C", "P-B", "P-A"])

    def test_workflow_dependencies_have_a_valid_deterministic_order(self):
        nodes = ["ingest", "retrieve", "policy", "draft", "review"]
        edges = [("ingest", "retrieve"), ("retrieve", "draft"), ("policy", "draft"), ("draft", "review")]
        self.assertEqual(topological_order(nodes, edges), ["ingest", "policy", "retrieve", "draft", "review"])

    def test_workflow_dependencies_reject_invalid_graphs(self):
        with self.assertRaisesRegex(ValueError, "duplicate node ID"):
            topological_order(["A", "A"], [])
        with self.assertRaisesRegex(ValueError, "unknown node"):
            topological_order(["A"], [("A", "B")])
        with self.assertRaisesRegex(ValueError, "duplicate dependency edge"):
            topological_order(["A", "B"], [("A", "B"), ("A", "B")])
        with self.assertRaisesRegex(ValueError, "contains a cycle"):
            topological_order(["A", "B", "C"], [("A", "B"), ("B", "C"), ("C", "A")])


if __name__ == "__main__":
    unittest.main()
