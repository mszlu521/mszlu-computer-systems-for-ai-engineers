import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ProcessLabTest {
    private ProcessLabTest() {}

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mszlu-process-lab-");
        try {
            Path statePath = directory.resolve("state.txt");
            check(ProcessLab.run(statePath.toString()).persisted_counter() == 1, "first run persists one");
            var second = ProcessLab.run(statePath.toString());
            check(second.memory_counter() == 1 && second.persisted_counter() == 2,
                    "memory restarts while file state persists");

            Files.writeString(statePath, "private or corrupted");
            boolean rejected = false;
            try {
                ProcessLab.run(statePath.toString());
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            check(rejected, "corrupted file is rejected");
            check(Files.readString(statePath).equals("private or corrupted"), "corrupted file is preserved");

            Path processState = directory.resolve("process-state.txt");
            List<String> processOutputs = new ArrayList<>();
            for (int run = 0; run < 2; run++) {
                Process child = new ProcessBuilder(javaExecutable(), "-cp", System.getProperty("java.class.path"),
                        ProcessLab.class.getName(), processState.toString()).redirectErrorStream(true).start();
                String output;
                try (InputStream stream = child.getInputStream()) {
                    output = new String(stream.readAllBytes());
                }
                check(child.waitFor() == 0, "child JVM exits successfully: " + output);
                processOutputs.add(output);
            }
            check(processOutputs.get(0).contains("memory_counter=1")
                    && processOutputs.get(1).contains("memory_counter=1"), "memory counter restarts in child JVMs");
            check(processOutputs.get(0).contains("persisted_counter=1")
                    && processOutputs.get(1).contains("persisted_counter=2"), "child JVMs reuse persisted file state");
            System.out.println("ProcessLabTest: all checks passed");
        } finally {
            Files.deleteIfExists(directory.resolve("state.txt"));
            Files.deleteIfExists(directory.resolve("process-state.txt"));
            Files.deleteIfExists(directory);
        }
    }

    private static String javaExecutable() {
        String executable = System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java";
        return Path.of(System.getProperty("java.home"), "bin", executable).toString();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
