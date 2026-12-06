import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class ConcurrencyLab {
    static final int JOB_COUNT = 24;
    static final int MAX_WORKERS = 3;
    static final int QUEUE_CAPACITY = 4;

    private ConcurrencyLab() {}

    static Result runWorkload(int jobCount) throws InterruptedException, ExecutionException {
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        List<Integer> completed = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(MAX_WORKERS);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<Integer>>();
            for (int job = 0; job < jobCount; job++) {
                int jobID = job;
                futures.add(executor.submit(() -> {
                    int current = active.incrementAndGet();
                    peak.accumulateAndGet(current, Math::max);
                    try {
                        Thread.sleep(10);
                        return jobID;
                    } finally {
                        active.decrementAndGet();
                    }
                }));
            }
            for (var future : futures) completed.add(future.get());
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        }
        return new Result(jobCount, MAX_WORKERS, peak.get(), completed.size());
    }

    static Result runWorkload() throws InterruptedException, ExecutionException {
        return runWorkload(JOB_COUNT);
    }

    static BoundedResult runBoundedWorkload() throws InterruptedException, ExecutionException {
        int accepted = Math.min(JOB_COUNT, MAX_WORKERS + QUEUE_CAPACITY);
        Result result = runWorkload(accepted);
        return new BoundedResult(JOB_COUNT, MAX_WORKERS, QUEUE_CAPACITY, accepted,
                JOB_COUNT - accepted, result.max_active(), result.completed());
    }

    static UpdateResult runLostUpdate() throws InterruptedException, ExecutionException {
        int[] counter = {0};
        Object fieldLock = new Object();
        CountDownLatch bothRead = new CountDownLatch(2);
        CountDownLatch allowWrites = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<?>>(2);
            for (int index = 0; index < 2; index++) {
                futures.add(executor.submit(() -> {
                    int snapshot;
                    synchronized (fieldLock) {
                        snapshot = counter[0];
                    }
                    bothRead.countDown();
                    allowWrites.await();
                    synchronized (fieldLock) {
                        counter[0] = snapshot + 1;
                    }
                    return null;
                }));
            }
            bothRead.await();
            allowWrites.countDown();
            for (var future : futures) future.get();
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        }
        return new UpdateResult(2, counter[0]);
    }

    static UpdateResult runProtectedUpdate() throws InterruptedException, ExecutionException {
        int[] counter = {0};
        Object lock = new Object();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var futures = new ArrayList<java.util.concurrent.Future<?>>(2);
            for (int index = 0; index < 2; index++) {
                futures.add(executor.submit(() -> {
                    synchronized (lock) {
                        counter[0]++;
                    }
                    return null;
                }));
            }
            for (var future : futures) future.get();
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) executor.shutdownNow();
        }
        return new UpdateResult(2, counter[0]);
    }

    static java.util.Map<String, CancellationResult> runCancellation(boolean requestCancel) throws InterruptedException {
        var results = new java.util.LinkedHashMap<String, CancellationResult>();
        for (String phase : List.of("before_commit", "after_commit")) {
            CountDownLatch ready = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            AtomicInteger committed = new AtomicInteger();
            Thread worker = new Thread(() -> {
                if (phase.equals("after_commit")) committed.incrementAndGet();
                ready.countDown();
                try {
                    release.await();
                    if (Thread.currentThread().isInterrupted()) return;
                    committed.incrementAndGet();
                } catch (InterruptedException cancelled) {
                    Thread.currentThread().interrupt();
                }
            }, "course-cancellation-worker");
            worker.start();
            try {
                if (!ready.await(2, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("worker did not reach the checkpoint");
                }
                if (requestCancel) worker.interrupt();
                release.countDown();
                worker.join(2000);
                if (worker.isAlive()) throw new IllegalStateException("worker did not finish");
                results.put(phase, new CancellationResult(requestCancel, true, committed.get()));
            } finally {
                worker.interrupt();
                release.countDown();
                worker.join(2000);
            }
        }
        return results;
    }

    record CancellationResult(boolean cancel_requested, boolean worker_finished, int committed_records) {
        String toJson() {
            return "{\"cancel_requested\":" + cancel_requested + ",\"worker_finished\":" + worker_finished
                    + ",\"committed_records\":" + committed_records + "}";
        }
    }

    record Result(int jobs, int max_workers, int max_active, int completed) {
        String toJson() {
            return "{\"jobs\":" + jobs + ",\"max_workers\":" + max_workers
                    + ",\"max_active\":" + max_active + ",\"completed\":" + completed + "}";
        }
    }
    record BoundedResult(int jobs, int max_workers, int queue_capacity, int accepted,
                         int rejected, int max_active, int completed) {
        String toJson() {
            return "{\"jobs\":" + jobs + ",\"max_workers\":" + max_workers
                    + ",\"queue_capacity\":" + queue_capacity + ",\"accepted\":" + accepted
                    + ",\"rejected\":" + rejected + ",\"max_active\":" + max_active
                    + ",\"completed\":" + completed + "}";
        }
    }
    record UpdateResult(int expected, int actual) {
        String toJson() {
            return "{\"expected\":" + expected + ",\"actual\":" + actual + "}";
        }
    }

    public static void main(String[] args) throws InterruptedException, ExecutionException {
        if (args.length == 1 && args[0].equals("--cancel")) {
            var result = runCancellation(true);
            System.out.println("{\"before_commit\":" + result.get("before_commit").toJson()
                    + ",\"after_commit\":" + result.get("after_commit").toJson() + "}");
            return;
        }
        System.out.println(runWorkload().toJson());
        System.out.println(runBoundedWorkload().toJson());
        System.out.println("{\"lost_update\":" + runLostUpdate().toJson()
                + ",\"protected_update\":" + runProtectedUpdate().toJson() + "}");
    }
}
