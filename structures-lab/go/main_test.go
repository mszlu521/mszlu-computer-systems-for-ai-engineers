package main

import (
	"fmt"
	"reflect"
	"strings"
	"testing"
)

func TestBoundedQueueRejectsOverflowAndPreservesFIFO(t *testing.T) {
	queue, err := NewBoundedQueue(2)
	if err != nil {
		t.Fatal(err)
	}
	if !queue.Enqueue("T-01") || !queue.Enqueue("T-02") || queue.Enqueue("T-03") {
		t.Fatal("enqueue results do not respect capacity")
	}
	if queue.Len() != 2 {
		t.Fatalf("queue length = %d, want 2", queue.Len())
	}
	first, ok := queue.Dequeue()
	if !ok || first != "T-01" || !queue.Enqueue("T-03") {
		t.Fatalf("first dequeue = %q, %t; expected FIFO T-01 and a free slot", first, ok)
	}
	second, _ := queue.Dequeue()
	third, _ := queue.Dequeue()
	if second != "T-02" || third != "T-03" || queue.Len() != 0 {
		t.Fatalf("remaining order = %q, %q; want T-02, T-03", second, third)
	}
	if _, ok := queue.Dequeue(); ok {
		t.Fatal("empty queue returned an item")
	}
}

func TestQueueRequiresPositiveCapacity(t *testing.T) {
	if _, err := NewBoundedQueue(0); err == nil {
		t.Fatal("zero capacity was accepted")
	}
}

func TestQueueLongLivedNonemptyWorkloadCompactsConsumedSlots(t *testing.T) {
	queue, _ := NewBoundedQueue(2)
	queue.Enqueue("T-0")
	queue.Enqueue("T-1")
	for i := 0; i < 10000; i++ {
		got, ok := queue.Dequeue()
		if !ok || got != fmt.Sprintf("T-%d", i) {
			t.Fatal("FIFO broken")
		}
		if !queue.Enqueue(fmt.Sprintf("T-%d", i+2)) {
			t.Fatal("free slot not reused")
		}
		if len(queue.items) > 64 {
			t.Fatal("consumed slots grow without bound")
		}
	}
}

func TestRedactionDependencyAndLargeTopKExercise(t *testing.T) {
	nodes := []string{"ingest", "retrieve", "policy", "draft", "review", "redact"}
	edges := [][2]string{{"ingest", "retrieve"}, {"retrieve", "draft"}, {"policy", "draft"}, {"draft", "review"}, {"retrieve", "redact"}, {"redact", "draft"}}
	order, err := TopologicalOrder(nodes, edges)
	if err != nil || strings.Join(order, ",") != "ingest,policy,retrieve,redact,draft,review" {
		t.Fatalf("bad redaction order: %v %v", order, err)
	}
	if _, err := TopologicalOrder(nodes, append(edges, [2]string{"draft", "retrieve"})); err == nil {
		t.Fatal("cycle accepted")
	}
	items := make([]Candidate, 10000)
	for i := range items {
		items[i] = Candidate{ID: fmt.Sprintf("P-%05d", i), Score: (i*37)%101 - 50}
	}
	ordered, err := SortedCandidates(items)
	if err != nil {
		t.Fatal(err)
	}
	for _, k := range []int{0, 1, 5, 10001} {
		got, err := TopK(items, k)
		if err != nil {
			t.Fatalf("wrong TopK(%d): %v", k, err)
		}
		if len(got) != min(k, len(items)) {
			t.Fatal("wrong result length")
		}
		for i := range got {
			if got[i] != ordered[i] {
				t.Fatalf("wrong TopK(%d) item %d", k, i)
			}
		}
	}
	best, _ := TopK(items, 5)
	wantIDs := []string{"P-00030", "P-00131", "P-00232", "P-00333", "P-00434"}
	for i := range best {
		if best[i].ID != wantIDs[i] {
			t.Fatal("large Top5 differs from hand calculation")
		}
	}
	if _, err := TopK([]Candidate{{ID: "P-A", Score: 1}, {ID: "P-A", Score: 2}}, 0); err == nil {
		t.Fatal("K0 accepted duplicate ID")
	}
}

func TestPriorityQueueUsesDescendingScoreThenAscendingID(t *testing.T) {
	queue := NewStablePriorityQueue()
	for _, item := range []Candidate{{ID: "P-C", Score: 4}, {ID: "P-B", Score: 7}, {ID: "P-A", Score: 7}} {
		if err := queue.Add(item); err != nil {
			t.Fatal(err)
		}
	}
	for _, want := range []string{"P-A", "P-B", "P-C"} {
		item, ok := queue.Pop()
		if !ok || item.ID != want {
			t.Fatalf("Pop() = %+v, %t; want %s", item, ok, want)
		}
	}
	if _, ok := queue.Pop(); ok {
		t.Fatal("empty priority queue returned an item")
	}
}

func TestPriorityQueueRejectsDuplicatePendingID(t *testing.T) {
	queue := NewStablePriorityQueue()
	if err := queue.Add(Candidate{ID: "P-A", Score: 7}); err != nil {
		t.Fatal(err)
	}
	if err := queue.Add(Candidate{ID: "P-A", Score: 3}); err == nil {
		t.Fatal("duplicate pending ID was accepted")
	}
	item, ok := queue.Pop()
	if !ok || item.Score != 7 {
		t.Fatalf("original candidate changed after rejected duplicate: %+v", item)
	}
}

func TestPriorityQueueRejectsBlankID(t *testing.T) {
	queue := NewStablePriorityQueue()
	if err := queue.Add(Candidate{ID: "  ", Score: 1}); err == nil {
		t.Fatal("blank ID was accepted")
	}
	if queue.Len() != 0 {
		t.Fatal("rejected candidate changed queue")
	}
}

func TestTopKIsLimitedAndDeterministic(t *testing.T) {
	candidates := []Candidate{{ID: "P-C", Score: 4}, {ID: "P-B", Score: 7}, {ID: "P-A", Score: 7}}
	got, err := TopK(candidates, 2)
	if err != nil || len(got) != 2 || got[0].ID != "P-A" || got[1].ID != "P-B" {
		t.Fatalf("TopK() = %+v, %v; want P-A, P-B", got, err)
	}
	empty, err := TopK(candidates, 0)
	if err != nil || len(empty) != 0 {
		t.Fatalf("TopK(..., 0) = %+v, %v; want empty", empty, err)
	}
	if _, err := TopK(candidates, -1); err == nil {
		t.Fatal("negative limit was accepted")
	}
}

func TestTopKKeepsOnlyBestCandidatesAndValidatesAllIDs(t *testing.T) {
	candidates := []Candidate{{ID: "P-Z", Score: 1}, {ID: "P-C", Score: 7}, {ID: "P-B", Score: 7}, {ID: "P-A", Score: 7}, {ID: "P-X", Score: 2}}
	got, err := TopK(candidates, 2)
	if err != nil || len(got) != 2 || got[0].ID != "P-A" || got[1].ID != "P-B" {
		t.Fatalf("TopK() = %+v, %v; want P-A, P-B", got, err)
	}
	if _, err := TopK([]Candidate{{ID: "P-A", Score: 10}, {ID: "P-A", Score: 1}}, 1); err == nil {
		t.Fatal("duplicate ID outside the retained heap was not rejected")
	}
	if _, err := TopK([]Candidate{{ID: "P-A", Score: 10}, {ID: " ", Score: 1}}, 1); err == nil {
		t.Fatal("invalid ID outside the retained heap was not rejected")
	}
	large := make([]Candidate, 257)
	for i := range large {
		large[i] = Candidate{ID: fmt.Sprintf("P-%03d", i), Score: (i*37)%11 - 5}
	}
	all, err := SortedCandidates(large)
	if err != nil {
		t.Fatal(err)
	}
	for _, limit := range []int{0, 1, 2, 16, len(large), len(large) + 5} {
		got, err := TopK(large, limit)
		wantCount := min(limit, len(all))
		if err != nil || len(got) != wantCount {
			t.Fatalf("TopK limit %d = %d items, %v; want %d", limit, len(got), err, wantCount)
		}
		for i := range got {
			if got[i] != all[i] {
				t.Fatalf("TopK limit %d item %d = %+v, want %+v", limit, i, got[i], all[i])
			}
		}
	}
}

func TestStackChecksNestedDelimiters(t *testing.T) {
	for _, test := range []struct {
		tokens []string
		want   bool
	}{{[]string{"(", "[", "]", ")"}, true}, {[]string{"(", "[", ")", "]"}, false}, {[]string{"(", "["}, false}} {
		got, err := BalancedDelimiters(test.tokens)
		if err != nil || got != test.want {
			t.Fatalf("BalancedDelimiters(%v) = %t, %v; want %t", test.tokens, got, err, test.want)
		}
	}
	if _, err := BalancedDelimiters([]string{"word"}); err == nil {
		t.Fatal("unsupported token was accepted")
	}
}

func TestTreePreorderRejectsRepeatedNodesAndCycles(t *testing.T) {
	root := &TreeNode{ID: "root", Children: []*TreeNode{{ID: "A", Children: []*TreeNode{{ID: "A-1"}}}, {ID: "B"}}}
	got, err := PreorderIDs(root)
	if err != nil || strings.Join(got, ",") != "root,A,A-1,B" {
		t.Fatalf("PreorderIDs() = %v, %v", got, err)
	}
	duplicate := &TreeNode{ID: "root", Children: []*TreeNode{{ID: "A"}, {ID: "A"}}}
	if _, err := PreorderIDs(duplicate); err == nil {
		t.Fatal("duplicate IDs were accepted")
	}
	cycle := &TreeNode{ID: "loop"}
	cycle.Children = []*TreeNode{cycle}
	if _, err := PreorderIDs(cycle); err == nil || !strings.Contains(err.Error(), "cycle detected") {
		t.Fatalf("cycle result = %v; want cycle error", err)
	}
}

func TestSortingUsesSameOrderWithoutMutatingInput(t *testing.T) {
	candidates := []Candidate{{ID: "P-C", Score: 4}, {ID: "P-B", Score: 7}, {ID: "P-A", Score: 7}}
	got, err := SortedCandidates(candidates)
	if err != nil || got[0].ID != "P-A" || got[1].ID != "P-B" || got[2].ID != "P-C" {
		t.Fatalf("SortedCandidates() = %+v, %v", got, err)
	}
	if candidates[0].ID != "P-C" {
		t.Fatal("sorting mutated input order")
	}
}

func TestWorkflowDependenciesHaveValidDeterministicOrder(t *testing.T) {
	nodes := []string{"ingest", "retrieve", "policy", "draft", "review"}
	edges := [][2]string{{"ingest", "retrieve"}, {"retrieve", "draft"}, {"policy", "draft"}, {"draft", "review"}}
	got, err := TopologicalOrder(nodes, edges)
	want := []string{"ingest", "policy", "retrieve", "draft", "review"}
	if err != nil || !reflect.DeepEqual(got, want) {
		t.Fatalf("TopologicalOrder() = %v, %v; want %v", got, err, want)
	}
}

func TestWorkflowDependenciesRejectInvalidGraphs(t *testing.T) {
	if _, err := TopologicalOrder([]string{"A", "A"}, nil); err == nil || !strings.Contains(err.Error(), "duplicate node ID") {
		t.Fatalf("duplicate node error = %v", err)
	}
	if _, err := TopologicalOrder([]string{"A"}, [][2]string{{"A", "B"}}); err == nil || !strings.Contains(err.Error(), "unknown node") {
		t.Fatalf("unknown node error = %v", err)
	}
	if _, err := TopologicalOrder([]string{"A", "B"}, [][2]string{{"A", "B"}, {"A", "B"}}); err == nil || !strings.Contains(err.Error(), "duplicate dependency edge") {
		t.Fatalf("duplicate edge error = %v", err)
	}
	if _, err := TopologicalOrder([]string{"A", "B", "C"}, [][2]string{{"A", "B"}, {"B", "C"}, {"C", "A"}}); err == nil || !strings.Contains(err.Error(), "contains a cycle") {
		t.Fatalf("cycle error = %v", err)
	}
}
