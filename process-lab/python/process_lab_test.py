import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from process_lab import run


class ProcessLabTest(unittest.TestCase):
    def test_separate_os_processes_restart_memory_and_reuse_file_state(self):
        with tempfile.TemporaryDirectory() as directory:
            state_file = Path(directory) / "state.txt"
            script = Path(__file__).with_name("process_lab.py")
            outputs = [
                subprocess.run(
                    [sys.executable, str(script), str(state_file)],
                    check=True,
                    capture_output=True,
                    text=True,
                )
                for _ in range(2)
            ]
            first, second = (json.loads(result.stdout) for result in outputs)
            self.assertEqual(first["memory_counter"], 1)
            self.assertEqual(second["memory_counter"], 1)
            self.assertEqual(first["persisted_counter"], 1)
            self.assertEqual(second["persisted_counter"], 2)
            self.assertEqual(first["state_path"], second["state_path"])

    def test_file_state_survives_separate_invocations(self):
        with tempfile.TemporaryDirectory() as directory:
            state_file = Path(directory) / "state.txt"
            self.assertEqual(run(state_file)["persisted_counter"], 1)
            second = run(state_file)
            self.assertEqual(second["memory_counter"], 1)
            self.assertEqual(second["persisted_counter"], 2)

    def test_invalid_state_is_rejected_without_overwrite(self):
        with tempfile.TemporaryDirectory() as directory:
            state_file = Path(directory) / "state.txt"
            state_file.write_text("private or corrupted", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "non-negative integer"):
                run(state_file)
            self.assertEqual(state_file.read_text(encoding="utf-8"), "private or corrupted")


if __name__ == "__main__":
    unittest.main()
