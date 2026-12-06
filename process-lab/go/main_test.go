package main

import (
	"encoding/json"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
)

func TestProcessLabChildProcess(t *testing.T) {
	path := os.Getenv("MSZLU_PROCESS_LAB_CHILD_PATH")
	if path == "" {
		return
	}
	result, err := run(path)
	if err != nil {
		t.Fatal(err)
	}
	if err := json.NewEncoder(os.Stdout).Encode(result); err != nil {
		t.Fatal(err)
	}
}

func TestSeparateOSProcessesRestartMemoryAndReuseFileState(t *testing.T) {
	path := filepath.Join(t.TempDir(), "state.txt")
	outputs := make([]Result, 0, 2)
	for range 2 {
		command := exec.Command(os.Args[0], "-test.run=^TestProcessLabChildProcess$")
		command.Env = append(os.Environ(), "MSZLU_PROCESS_LAB_CHILD_PATH="+path)
		stdout, err := command.Output()
		if err != nil {
			t.Fatalf("child process failed: %v", err)
		}
		var result Result
		line := strings.SplitN(string(stdout), "\n", 2)[0]
		if err := json.Unmarshal([]byte(line), &result); err != nil {
			t.Fatalf("decode child output %q: %v", stdout, err)
		}
		outputs = append(outputs, result)
	}
	if outputs[0].MemoryCounter != 1 || outputs[1].MemoryCounter != 1 ||
		outputs[0].PersistedCounter != 1 || outputs[1].PersistedCounter != 2 ||
		outputs[0].StatePath != outputs[1].StatePath {
		t.Fatalf("separate process results = %+v", outputs)
	}
}

func TestFilePersistsAcrossInvocationsWhileMemoryRestarts(t *testing.T) {
	path := filepath.Join(t.TempDir(), "state.txt")
	first, err := run(path)
	if err != nil || first.PersistedCounter != 1 {
		t.Fatalf("first run = %+v, err %v", first, err)
	}
	second, err := run(path)
	if err != nil || second.MemoryCounter != 1 || second.PersistedCounter != 2 {
		t.Fatalf("second run = %+v, err %v", second, err)
	}
}

func TestInvalidStateIsRejectedWithoutOverwrite(t *testing.T) {
	path := filepath.Join(t.TempDir(), "state.txt")
	if err := os.WriteFile(path, []byte("private or corrupted"), 0600); err != nil {
		t.Fatal(err)
	}
	_, err := run(path)
	if err == nil || !strings.Contains(err.Error(), "state file") {
		t.Fatalf("invalid state error = %v", err)
	}
	content, readErr := os.ReadFile(path)
	if readErr != nil || string(content) != "private or corrupted" {
		t.Fatalf("state file changed: %q, err %v", content, readErr)
	}
}
