import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ProcessLab {
    private static final int MAX_STATE = Integer.MAX_VALUE - 1;

    private ProcessLab() {}

    record Result(long process_id, String working_directory, String state_path,
                  int memory_counter, int persisted_counter) {}

    static Result run(String stateArgument) throws IOException {
        Path statePath = Path.of(stateArgument).toAbsolutePath().normalize();
        int persisted = 0;
        if (Files.exists(statePath)) {
            String content = Files.readString(statePath).trim();
            try {
                persisted = Integer.parseInt(content);
            } catch (NumberFormatException error) {
                throw new IllegalArgumentException("state file must contain a non-negative integer", error);
            }
            if (persisted < 0) throw new IllegalArgumentException("state file must contain a non-negative integer");
        }
        if (persisted >= MAX_STATE) throw new IllegalArgumentException("state counter reached the supported limit");
        int memoryCounter = 0;
        memoryCounter++;
        persisted++;
        Files.writeString(statePath, persisted + System.lineSeparator());
        return new Result(ProcessHandle.current().pid(), Path.of("").toAbsolutePath().normalize().toString(),
                statePath.toString(), memoryCounter, persisted);
    }

    public static void main(String[] args) throws IOException {
        String path = args.length == 0 ? "state.txt" : args[0];
        try {
            System.out.println(run(path));
        } catch (IllegalArgumentException error) {
            System.err.println(error.getMessage());
            System.exit(1);
        }
    }
}
