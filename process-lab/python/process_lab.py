import json
import os
import sys
from pathlib import Path

MAX_STATE = 2147483646


def run(state_path):
    path = Path(state_path).resolve()
    if path.exists():
        content = path.read_text(encoding="utf-8").strip()
        try:
            persisted = int(content)
        except ValueError as error:
            raise ValueError("state file must contain a non-negative integer") from error
        if persisted < 0 or persisted >= MAX_STATE:
            raise ValueError("state file must contain a non-negative integer")
    else:
        persisted = 0

    memory_counter = 0
    memory_counter += 1
    persisted += 1
    path.write_text(f"{persisted}\n", encoding="utf-8")
    return {
        "process_id": os.getpid(),
        "working_directory": str(Path.cwd()),
        "state_path": str(path),
        "memory_counter": memory_counter,
        "persisted_counter": persisted,
    }


if __name__ == "__main__":
    state_file = sys.argv[1] if len(sys.argv) > 1 else "state.txt"
    print(json.dumps(run(state_file), ensure_ascii=False))
