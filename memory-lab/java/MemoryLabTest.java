public final class MemoryLabTest {
    public static void main(String[] args) {
        var report = MemoryLab.run(4096, 2);
        long expected = 4096L * 4095 / 2;
        if (report.workingSetBytes() != 4096 * 8 || report.results().size() != 3) {
            throw new AssertionError("unexpected report: " + report);
        }
        for (var result : report.results()) {
            if (result.checksum() != expected) throw new AssertionError("checksum mismatch: " + result);
        }
        expectRejected(() -> MemoryLab.run(300, 1));
        expectRejected(() -> MemoryLab.run(4096, 21));
        System.out.println("PASS memory access patterns and bounds");
    }

    private static void expectRejected(Runnable action) {
        try {
            action.run();
            throw new AssertionError("expected invalid parameters to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected validation result.
        }
    }
}
