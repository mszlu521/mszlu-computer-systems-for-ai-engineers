import unittest

from memory_lab import run


class MemoryLabTests(unittest.TestCase):
    def test_patterns_read_the_same_elements(self):
        result = run(size=4096, rounds=2)
        expected = 4096 * 4095 // 2
        self.assertEqual(result["working_set_bytes"], 4096 * 8)
        self.assertEqual({item["checksum"] for item in result["results"]}, {expected})
        self.assertEqual({item["pattern"] for item in result["results"]}, {"sequential", "interleaved", "permuted"})

    def test_rejects_size_that_breaks_stride_permutation(self):
        with self.assertRaisesRegex(ValueError, "power of two"):
            run(size=300, rounds=1)

    def test_rejects_unbounded_round_count(self):
        with self.assertRaisesRegex(ValueError, "rounds"):
            run(size=4096, rounds=21)


if __name__ == "__main__":
    unittest.main()
