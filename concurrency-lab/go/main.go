package main

import (
	"context"
	"encoding/json"
	"os"
	"sync"
	"sync/atomic"
	"time"
)

const (
	jobCount      = 24
	maxWorker     = 3
	queueCapacity = 4
)

type Result struct {
	Jobs       int32 `json:"jobs"`
	MaxWorkers int   `json:"max_workers"`
	MaxActive  int32 `json:"max_active"`
	Completed  int32 `json:"completed"`
}

func runWorkloadCount(count int32) Result {
	jobs := make(chan int32, count)
	for jobID := range count {
		jobs <- jobID
	}
	close(jobs)

	var active, peak, completed int32
	var workers sync.WaitGroup
	for range maxWorker {
		workers.Add(1)
		go func() {
			defer workers.Done()
			for range jobs {
				current := atomic.AddInt32(&active, 1)
				for observed := atomic.LoadInt32(&peak); current > observed; observed = atomic.LoadInt32(&peak) {
					if atomic.CompareAndSwapInt32(&peak, observed, current) {
						break
					}
				}
				time.Sleep(10 * time.Millisecond)
				atomic.AddInt32(&active, -1)
				atomic.AddInt32(&completed, 1)
			}
		}()
	}
	workers.Wait()
	return Result{Jobs: count, MaxWorkers: maxWorker, MaxActive: atomic.LoadInt32(&peak), Completed: atomic.LoadInt32(&completed)}
}

func runWorkload() Result {
	return runWorkloadCount(jobCount)
}

type BoundedResult struct {
	Jobs          int32 `json:"jobs"`
	MaxWorkers    int   `json:"max_workers"`
	QueueCapacity int   `json:"queue_capacity"`
	Accepted      int32 `json:"accepted"`
	Rejected      int32 `json:"rejected"`
	MaxActive     int32 `json:"max_active"`
	Completed     int32 `json:"completed"`
}

func runBoundedWorkload() BoundedResult {
	accepted := int32(maxWorker + queueCapacity)
	if accepted > jobCount {
		accepted = jobCount
	}
	result := runWorkloadCount(accepted)
	return BoundedResult{
		Jobs: jobCount, MaxWorkers: maxWorker, QueueCapacity: queueCapacity,
		Accepted: accepted, Rejected: jobCount - accepted,
		MaxActive: result.MaxActive, Completed: result.Completed,
	}
}

type UpdateResult struct {
	Expected int `json:"expected"`
	Actual   int `json:"actual"`
}

func runLostUpdate() UpdateResult {
	var counter int
	var fieldLock sync.Mutex
	ready := make(chan struct{}, 2)
	release := make(chan struct{})
	var workers sync.WaitGroup
	for range 2 {
		workers.Add(1)
		go func() {
			defer workers.Done()
			fieldLock.Lock()
			snapshot := counter
			fieldLock.Unlock()
			ready <- struct{}{}
			<-release
			fieldLock.Lock()
			counter = snapshot + 1
			fieldLock.Unlock()
		}()
	}
	<-ready
	<-ready
	close(release)
	workers.Wait()
	return UpdateResult{Expected: 2, Actual: counter}
}

func runProtectedUpdate() UpdateResult {
	var counter int
	var lock sync.Mutex
	var workers sync.WaitGroup
	for range 2 {
		workers.Add(1)
		go func() {
			defer workers.Done()
			lock.Lock()
			counter++
			lock.Unlock()
		}()
	}
	workers.Wait()
	return UpdateResult{Expected: 2, Actual: counter}
}

func main() {
	if len(os.Args) == 2 && os.Args[1] == "--cancel" {
		if err := json.NewEncoder(os.Stdout).Encode(runCancellation(true)); err != nil {
			panic(err)
		}
		return
	}
	if err := json.NewEncoder(os.Stdout).Encode(runWorkload()); err != nil {
		panic(err)
	}
	if err := json.NewEncoder(os.Stdout).Encode(runBoundedWorkload()); err != nil {
		panic(err)
	}
	updates := map[string]UpdateResult{
		"lost_update": runLostUpdate(), "protected_update": runProtectedUpdate(),
	}
	if err := json.NewEncoder(os.Stdout).Encode(updates); err != nil {
		panic(err)
	}
}

type CancellationResult struct {
	CancelRequested  bool `json:"cancel_requested"`
	WorkerFinished   bool `json:"worker_finished"`
	CommittedRecords int  `json:"committed_records"`
}

func runCancellation(requestCancel bool) map[string]CancellationResult {
	results := make(map[string]CancellationResult)
	for _, phase := range []string{"before_commit", "after_commit"} {
		ctx, cancel := context.WithCancel(context.Background())
		ready := make(chan struct{})
		release := make(chan struct{})
		finished := make(chan struct{})
		committed := 0
		go func() {
			defer close(finished)
			if phase == "after_commit" {
				committed++ // A synthetic effect that cancellation cannot undo.
			}
			close(ready)
			<-release
			if ctx.Err() != nil { // A cooperative checkpoint before the next effect.
				return
			}
			committed++
		}()
		select {
		case <-ready:
		case <-time.After(2 * time.Second):
			cancel()
			close(release)
			panic("worker did not reach the observation point")
		}
		if requestCancel {
			cancel()
		}
		close(release)
		select {
		case <-finished:
		case <-time.After(2 * time.Second):
			cancel()
			panic("worker did not finish after cancellation")
		}
		results[phase] = CancellationResult{ctx.Err() == context.Canceled, true, committed}
		cancel()
	}
	return results
}
