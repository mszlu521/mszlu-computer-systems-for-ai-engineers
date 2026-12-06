import json
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor


JOB_COUNT = 24
MAX_WORKERS = 3
QUEUE_CAPACITY = 4


def _run_workload(job_count):
    lock = threading.Lock()
    active = 0
    peak = 0

    def handle(job_id):
        nonlocal active, peak
        with lock:
            active += 1
            peak = max(peak, active)
        try:
            time.sleep(0.01)
            return job_id
        finally:
            with lock:
                active -= 1

    with ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
        completed = list(executor.map(handle, range(job_count)))
    return {"jobs": job_count, "max_workers": MAX_WORKERS, "max_active": peak, "completed": len(completed)}


def run_workload():
    return _run_workload(JOB_COUNT)


def run_bounded_workload():
    accepted = min(JOB_COUNT, MAX_WORKERS + QUEUE_CAPACITY)
    result = _run_workload(accepted)
    return {
        "jobs": JOB_COUNT,
        "max_workers": MAX_WORKERS,
        "queue_capacity": QUEUE_CAPACITY,
        "accepted": accepted,
        "rejected": JOB_COUNT - accepted,
        "max_active": result["max_active"],
        "completed": result["completed"],
    }


def run_lost_update():
    counter = [0]
    field_lock = threading.Lock()
    both_read = threading.Barrier(2)

    def increment_from_snapshot():
        with field_lock:
            snapshot = counter[0]
        both_read.wait(timeout=2)
        with field_lock:
            counter[0] = snapshot + 1

    with ThreadPoolExecutor(max_workers=2) as executor:
        list(executor.map(lambda _index: increment_from_snapshot(), range(2)))
    return {"initial": 0, "expected": 2, "actual": counter[0]}


def run_protected_update():
    counter = [0]
    lock = threading.Lock()

    def increment():
        with lock:
            counter[0] += 1

    with ThreadPoolExecutor(max_workers=2) as executor:
        list(executor.map(lambda _index: increment(), range(2)))
    return {"expected": 2, "actual": counter[0]}


def run_cancellation(request_cancel=True):
    results = {}
    for phase in ("before_commit", "after_commit"):
        ready = threading.Event()
        cancel = threading.Event()
        release = threading.Event()
        finished = threading.Event()
        writes = []

        def worker():
            try:
                if phase == "after_commit":
                    writes.append("synthetic committed record")
                ready.set()
                if not release.wait(timeout=2):
                    raise TimeoutError("controller did not release the checkpoint")
                if cancel.is_set():
                    return
                writes.append("synthetic next committed record")
            finally:
                finished.set()

        with ThreadPoolExecutor(max_workers=1) as executor:
            future = executor.submit(worker)
            if not ready.wait(timeout=2):
                cancel.set()
                release.set()
                raise TimeoutError("worker did not reach the observation point")
            if request_cancel:
                cancel.set()
            release.set()
            future.result(timeout=2)
        results[phase] = {
            "cancel_requested": cancel.is_set(),
            "worker_finished": finished.is_set(),
            "committed_records": len(writes),
        }
    return results


if __name__ == "__main__":
    if sys.argv[1:] == ["--cancel"]:
        print(json.dumps(run_cancellation()))
    else:
        print(json.dumps(run_workload()))
        print(json.dumps(run_bounded_workload()))
        print(json.dumps({"lost_update": run_lost_update(), "protected_update": run_protected_update()}))
