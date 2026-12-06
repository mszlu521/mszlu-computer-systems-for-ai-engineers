import argparse
import json
import statistics
import time
from array import array

MEASURED_SCANS = 32


def _validate(size, rounds):
    if size < 256 or size > 4_194_304 or size & (size - 1) != 0 or size % 8 != 0:
        raise ValueError("size must be a power of two between 256 and 4194304")
    if rounds < 1 or rounds > 20:
        raise ValueError("rounds must be between 1 and 20")


def _sum_sequential(values):
    total = 0
    for value in values:
        total += value
    return total


def _sum_interleaved(values):
    total = 0
    for offset in range(8):
        for chunk in range(len(values) // 8):
            total += values[chunk * 8 + offset]
    return total


def _sum_permuted(values):
    total = 0
    index = 0
    step = len(values) // 2 + 1
    for _ in range(len(values)):
        total += values[index]
        index = (index + step) & (len(values) - 1)
    return total


def run(size=262_144, rounds=5):
    _validate(size, rounds)
    values = array("Q", range(size))
    expected = size * (size - 1) // 2
    patterns = {
        "sequential": _sum_sequential,
        "interleaved": _sum_interleaved,
        "permuted": _sum_permuted,
    }
    results = []
    for name, scan in patterns.items():
        timings = []
        checksum = 0
        scan(values)
        for _ in range(rounds):
            started = time.perf_counter_ns()
            for _ in range(MEASURED_SCANS):
                checksum = scan(values)
            timings.append((time.perf_counter_ns() - started) // MEASURED_SCANS)
        if checksum != expected:
            raise RuntimeError(f"checksum mismatch for {name}")
        results.append({"pattern": name, "median_ns": int(statistics.median(timings)), "checksum": checksum})
    return {"elements": size, "working_set_bytes": len(values) * values.itemsize, "rounds": rounds, "results": results}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--size", type=int, default=262_144)
    parser.add_argument("--rounds", type=int, default=5)
    args = parser.parse_args()
    try:
        print(json.dumps(run(args.size, args.rounds)))
    except (ValueError, RuntimeError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
