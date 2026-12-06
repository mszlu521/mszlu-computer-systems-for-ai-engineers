package main

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strconv"
	"strings"
)

const maxState = int64(2147483646)

type Result struct {
	ProcessID        int    `json:"process_id"`
	WorkingDirectory string `json:"working_directory"`
	StatePath        string `json:"state_path"`
	MemoryCounter    int    `json:"memory_counter"`
	PersistedCounter int64  `json:"persisted_counter"`
}

func run(statePath string) (Result, error) {
	absolutePath, err := filepath.Abs(statePath)
	if err != nil {
		return Result{}, err
	}
	content, err := os.ReadFile(absolutePath)
	persisted := int64(0)
	if err == nil {
		persisted, err = strconv.ParseInt(strings.TrimSpace(string(content)), 10, 32)
		if err != nil || persisted < 0 {
			return Result{}, errors.New("state file must contain a non-negative 32-bit integer")
		}
	} else if !errors.Is(err, os.ErrNotExist) {
		return Result{}, err
	}
	if persisted >= maxState {
		return Result{}, errors.New("state counter reached the supported limit")
	}
	workingDirectory, err := os.Getwd()
	if err != nil {
		return Result{}, err
	}
	persisted++
	memoryCounter := 0
	memoryCounter++
	if err := os.WriteFile(absolutePath, []byte(fmt.Sprintf("%d\n", persisted)), 0600); err != nil {
		return Result{}, err
	}
	return Result{
		ProcessID:        os.Getpid(),
		WorkingDirectory: workingDirectory,
		StatePath:        absolutePath,
		MemoryCounter:    memoryCounter,
		PersistedCounter: persisted,
	}, nil
}

func main() {
	statePath := "state.txt"
	if len(os.Args) > 1 {
		statePath = os.Args[1]
	}
	result, err := run(statePath)
	if err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
	if err := json.NewEncoder(os.Stdout).Encode(result); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}
