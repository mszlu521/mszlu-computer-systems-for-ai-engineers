package main

import "testing"

func TestAccessPatternsReadTheSameValues(t *testing.T) {
	output, err := run(4096, 2)
	if err != nil {
		t.Fatal(err)
	}
	want := uint64(4096 * 4095 / 2)
	if output.WorkingSetBytes != 4096*8 || len(output.Results) != 3 {
		t.Fatalf("unexpected report: %+v", output)
	}
	for _, result := range output.Results {
		if result.Checksum != want {
			t.Errorf("%s checksum = %d, want %d", result.Pattern, result.Checksum, want)
		}
	}
}

func TestRunRejectsInvalidSizeAndRoundCount(t *testing.T) {
	if _, err := run(300, 1); err == nil {
		t.Fatal("run accepted a size that is not a power of two")
	}
	if _, err := run(4096, 21); err == nil {
		t.Fatal("run accepted more than 20 rounds")
	}
}
