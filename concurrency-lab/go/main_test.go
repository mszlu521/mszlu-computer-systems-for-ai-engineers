package main

import "testing"

func TestWorkloadRespectsLimitAndCompletes(t *testing.T) {
	result := runWorkload()
	if result.Jobs != jobCount || result.MaxWorkers != maxWorker || result.Completed != jobCount {
		t.Fatalf("unexpected workload result: %+v", result)
	}
	if result.MaxActive < 1 || result.MaxActive > int32(maxWorker) {
		t.Fatalf("peak active workers = %d, want 1..%d", result.MaxActive, maxWorker)
	}
}

func TestBoundedAdmissionRejectsOverflow(t *testing.T) {
	result := runBoundedWorkload()
	accepted := int32(maxWorker + queueCapacity)
	if accepted > jobCount {
		accepted = jobCount
	}
	if result.Accepted != accepted || result.Rejected != jobCount-accepted || result.Completed != accepted {
		t.Fatalf("unexpected bounded workload result: %+v", result)
	}
	if result.MaxActive < 1 || result.MaxActive > int32(maxWorker) {
		t.Fatalf("bounded peak active workers = %d, want 1..%d", result.MaxActive, maxWorker)
	}
}

func TestForcedLostUpdateAndProtectedIncrement(t *testing.T) {
	if result := runLostUpdate(); result.Expected != 2 || result.Actual != 1 {
		t.Fatalf("forced stale-snapshot result = %+v, want actual 1", result)
	}
	if result := runProtectedUpdate(); result.Expected != 2 || result.Actual != 2 {
		t.Fatalf("protected increment result = %+v, want actual 2", result)
	}
}

func TestCancellationWaitsForExitAndDoesNotUndoCommittedEffect(t *testing.T) {
	result := runCancellation(true)
	for phase, count := range map[string]int{"before_commit": 0, "after_commit": 1} {
		if got := result[phase]; !got.CancelRequested || !got.WorkerFinished || got.CommittedRecords != count {
			t.Fatalf("%s: %+v", phase, got)
		}
	}
}

func TestWithoutCancellationWorkerReachesNextWrite(t *testing.T) {
	result := runCancellation(false)
	for phase, count := range map[string]int{"before_commit": 1, "after_commit": 2} {
		if got := result[phase]; got.CancelRequested || !got.WorkerFinished || got.CommittedRecords != count {
			t.Fatalf("%s: %+v", phase, got)
		}
	}
}
