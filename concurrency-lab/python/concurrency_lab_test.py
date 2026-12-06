import unittest

from concurrency_lab import (
    JOB_COUNT,
    MAX_WORKERS,
    QUEUE_CAPACITY,
    run_bounded_workload,
    run_cancellation,
    run_lost_update,
    run_protected_update,
    run_workload,
)


class ConcurrencyLabTest(unittest.TestCase):
    def test_worker_limit_is_respected_and_all_jobs_finish(self):
        result = run_workload()
        self.assertEqual(result["jobs"], JOB_COUNT)
        self.assertEqual(result["max_workers"], MAX_WORKERS)
        self.assertGreaterEqual(result["max_active"], 1)
        self.assertLessEqual(result["max_active"], MAX_WORKERS)
        self.assertEqual(result["completed"], JOB_COUNT)

    def test_bounded_admission_rejects_overflow_before_work_starts(self):
        result = run_bounded_workload()
        expected_accepted = min(JOB_COUNT, MAX_WORKERS + QUEUE_CAPACITY)
        self.assertEqual(result["accepted"], expected_accepted)
        self.assertEqual(result["rejected"], JOB_COUNT - expected_accepted)
        self.assertEqual(result["completed"], expected_accepted)
        self.assertLessEqual(result["max_active"], MAX_WORKERS)

    def test_barrier_forces_lost_update_and_lock_preserves_increment(self):
        self.assertEqual(run_lost_update(), {"initial": 0, "expected": 2, "actual": 1})
        self.assertEqual(run_protected_update(), {"expected": 2, "actual": 2})

    def test_observed_cancellation_finishes_worker_but_keeps_committed_effect(self):
        result = run_cancellation()
        for phase, count in (("before_commit", 0), ("after_commit", 1)):
            self.assertEqual(result[phase], {
                "cancel_requested": True, "worker_finished": True,
                "committed_records": count,
            })

    def test_without_cancellation_worker_reaches_the_next_write(self):
        result = run_cancellation(request_cancel=False)
        self.assertEqual(result["before_commit"]["committed_records"], 1)
        self.assertEqual(result["after_commit"]["committed_records"], 2)
        self.assertTrue(all(not row["cancel_requested"] and row["worker_finished"]
                            for row in result.values()))


if __name__ == "__main__":
    unittest.main()
