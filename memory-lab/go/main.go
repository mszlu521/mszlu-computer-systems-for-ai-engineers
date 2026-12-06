package main

import (
	"encoding/json"
	"errors"
	"flag"
	"fmt"
	"os"
	"sort"
	"time"
)

type result struct {
	Pattern  string `json:"pattern"`
	MedianNS int64  `json:"median_ns"`
	Checksum uint64 `json:"checksum"`
}

type report struct {
	Elements        int      `json:"elements"`
	WorkingSetBytes int      `json:"working_set_bytes"`
	Rounds          int      `json:"rounds"`
	Results         []result `json:"results"`
}

const measuredScans = 32

func validate(size, rounds int) error {
	if size < 256 || size > 4_194_304 || size&(size-1) != 0 || size%8 != 0 {
		return errors.New("size must be a power of two between 256 and 4194304")
	}
	if rounds < 1 || rounds > 20 {
		return errors.New("rounds must be between 1 and 20")
	}
	return nil
}

func scan(values []uint64, pattern string) uint64 {
	var total uint64
	switch pattern {
	case "sequential":
		for _, value := range values {
			total += value
		}
	case "interleaved":
		for offset := 0; offset < 8; offset++ {
			for chunk := 0; chunk < len(values)/8; chunk++ {
				total += values[chunk*8+offset]
			}
		}
	case "permuted":
		index := 0
		step := len(values)/2 + 1
		for range values {
			total += values[index]
			index = (index + step) & (len(values) - 1)
		}
	}
	return total
}

func run(size, rounds int) (report, error) {
	if err := validate(size, rounds); err != nil {
		return report{}, err
	}
	values := make([]uint64, size)
	var expected uint64
	for i := range values {
		values[i] = uint64(i)
		expected += uint64(i)
	}
	output := report{Elements: size, WorkingSetBytes: len(values) * 8, Rounds: rounds}
	for _, pattern := range []string{"sequential", "interleaved", "permuted"} {
		_ = scan(values, pattern)
		timings := make([]int64, 0, rounds)
		var checksum uint64
		for range rounds {
			started := time.Now()
			for range measuredScans {
				checksum = scan(values, pattern)
			}
			timings = append(timings, time.Since(started).Nanoseconds()/measuredScans)
		}
		if checksum != expected {
			return report{}, fmt.Errorf("checksum mismatch for %s", pattern)
		}
		sort.Slice(timings, func(i, j int) bool { return timings[i] < timings[j] })
		output.Results = append(output.Results, result{Pattern: pattern, MedianNS: timings[len(timings)/2], Checksum: checksum})
	}
	return output, nil
}

func main() {
	size := flag.Int("size", 262_144, "number of 64-bit values (power of two)")
	rounds := flag.Int("rounds", 5, "timed rounds per access pattern")
	flag.Parse()
	output, err := run(*size, *rounds)
	if err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(2)
	}
	if err := json.NewEncoder(os.Stdout).Encode(output); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}
