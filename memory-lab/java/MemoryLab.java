import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MemoryLab {
    private static final int MEASURED_SCANS = 32;
    public record Result(String pattern, long medianNs, long checksum) {}
    public record Report(int elements, int workingSetBytes, int rounds, List<Result> results) {}

    private static void validate(int size, int rounds) {
        if (size < 256 || size > 4_194_304 || Integer.bitCount(size) != 1 || size % 8 != 0) {
            throw new IllegalArgumentException("size must be a power of two between 256 and 4194304");
        }
        if (rounds < 1 || rounds > 20) {
            throw new IllegalArgumentException("rounds must be between 1 and 20");
        }
    }

    private static long scan(long[] values, String pattern) {
        long total = 0;
        if (pattern.equals("sequential")) {
            for (long value : values) total += value;
        } else if (pattern.equals("interleaved")) {
            for (int offset = 0; offset < 8; offset++) {
                for (int chunk = 0; chunk < values.length / 8; chunk++) total += values[chunk * 8 + offset];
            }
        } else {
            int index = 0;
            int step = values.length / 2 + 1;
            for (int i = 0; i < values.length; i++) {
                total += values[index];
                index = (index + step) & (values.length - 1);
            }
        }
        return total;
    }

    public static Report run(int size, int rounds) {
        validate(size, rounds);
        long[] values = new long[size];
        long expected = 0;
        for (int i = 0; i < size; i++) {
            values[i] = i;
            expected += i;
        }
        List<Result> results = new ArrayList<>();
        for (String pattern : List.of("sequential", "interleaved", "permuted")) {
            scan(values, pattern);
            long[] timings = new long[rounds];
            long checksum = 0;
            for (int round = 0; round < rounds; round++) {
                long started = System.nanoTime();
                for (int repetition = 0; repetition < MEASURED_SCANS; repetition++) checksum = scan(values, pattern);
                timings[round] = (System.nanoTime() - started) / MEASURED_SCANS;
            }
            if (checksum != expected) throw new IllegalStateException("checksum mismatch for " + pattern);
            Arrays.sort(timings);
            results.add(new Result(pattern, timings[timings.length / 2], checksum));
        }
        return new Report(size, values.length * Long.BYTES, rounds, results);
    }

    public static void main(String[] args) {
        int size = 262_144;
        int rounds = 5;
        try {
            for (int i = 0; i < args.length; i += 2) {
                if (i + 1 >= args.length) throw new IllegalArgumentException("missing value for " + args[i]);
                int value = Integer.parseInt(args[i + 1]);
                if (args[i].equals("--size")) size = value;
                else if (args[i].equals("--rounds")) rounds = value;
                else throw new IllegalArgumentException("unknown option " + args[i]);
            }
            Report report = run(size, rounds);
            System.out.printf("elements=%d working_set_bytes=%d rounds=%d%n", report.elements(), report.workingSetBytes(), report.rounds());
            for (Result result : report.results()) {
                System.out.printf("pattern=%s median_ns=%d checksum=%d%n", result.pattern(), result.medianNs(), result.checksum());
            }
        } catch (IllegalArgumentException | IllegalStateException error) {
            System.err.println(error.getMessage());
            System.exit(2);
        }
    }
}
