public final class ConcurrencyLabTest {
    private ConcurrencyLabTest() {}

    public static void main(String[] args) throws Exception {
        var result = ConcurrencyLab.runWorkload();
        check(result.jobs() == 24, "all synthetic jobs are submitted");
        check(result.max_workers() == 3, "configured worker limit is three");
        check(result.max_active() >= 1 && result.max_active() <= result.max_workers(), "active work stays within the limit");
        check(result.completed() == result.jobs(), "all jobs finish");
        var bounded = ConcurrencyLab.runBoundedWorkload();
        int accepted = Math.min(24, 3 + ConcurrencyLab.QUEUE_CAPACITY);
        check(bounded.accepted() == accepted, "bounded admission accepts worker plus queue capacity");
        check(bounded.rejected() == 24 - accepted, "overflow is rejected");
        check(bounded.completed() == accepted, "accepted tasks finish");
        check(bounded.max_active() <= bounded.max_workers(), "bounded work stays within worker limit");
        var lost = ConcurrencyLab.runLostUpdate();
        check(lost.expected() == 2 && lost.actual() == 1, "both writes use the same stale snapshot");
        var protectedUpdate = ConcurrencyLab.runProtectedUpdate();
        check(protectedUpdate.expected() == 2 && protectedUpdate.actual() == 2, "lock protects the full increment");
        for (boolean cancel : new boolean[]{true, false}) {
            var resultWithCancel = ConcurrencyLab.runCancellation(cancel);
            for (String phase : java.util.List.of("before_commit", "after_commit")) {
                int expected = (phase.equals("after_commit") ? 1 : 0) + (cancel ? 0 : 1);
                var row = resultWithCancel.get(phase);
                check(row.cancel_requested() == cancel && row.worker_finished()
                        && row.committed_records() == expected, "cancellation checkpoint: " + phase);
            }
        }
        System.out.println("ConcurrencyLabTest: all checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
