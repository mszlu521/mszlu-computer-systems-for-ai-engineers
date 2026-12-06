package main

import (
	"container/heap"
	"errors"
	"fmt"
	"sort"
	"strings"
)

type BoundedQueue struct {
	capacity int
	items    []string
	head     int
}

func NewBoundedQueue(capacity int) (*BoundedQueue, error) {
	if capacity < 1 {
		return nil, errors.New("capacity must be positive")
	}
	return &BoundedQueue{capacity: capacity, items: make([]string, 0, capacity)}, nil
}

func (q *BoundedQueue) Enqueue(item string) bool {
	if len(q.items)-q.head >= q.capacity {
		return false
	}
	q.items = append(q.items, item)
	return true
}

func (q *BoundedQueue) Dequeue() (string, bool) {
	if q.head >= len(q.items) {
		return "", false
	}
	item := q.items[q.head]
	q.items[q.head] = ""
	q.head++
	if q.head == len(q.items) {
		q.items = q.items[:0]
		q.head = 0
	} else if q.head >= 32 && q.head*2 >= len(q.items) {
		remaining := copy(q.items, q.items[q.head:])
		clear(q.items[remaining:])
		q.items = q.items[:remaining]
		q.head = 0
	}
	return item, true
}

func (q *BoundedQueue) Len() int { return len(q.items) - q.head }

type Candidate struct {
	ID    string
	Score int
}

type TreeNode struct {
	ID       string
	Children []*TreeNode
}

type candidateHeap []Candidate

func (h candidateHeap) Len() int { return len(h) }
func (h candidateHeap) Less(i, j int) bool {
	if h[i].Score != h[j].Score {
		return h[i].Score > h[j].Score
	}
	return h[i].ID < h[j].ID
}
func (h candidateHeap) Swap(i, j int)   { h[i], h[j] = h[j], h[i] }
func (h *candidateHeap) Push(value any) { *h = append(*h, value.(Candidate)) }
func (h *candidateHeap) Pop() any {
	old := *h
	n := len(old)
	item := old[n-1]
	old[n-1] = Candidate{}
	*h = old[:n-1]
	return item
}

type StablePriorityQueue struct {
	items candidateHeap
	ids   map[string]struct{}
}

func NewStablePriorityQueue() *StablePriorityQueue {
	q := &StablePriorityQueue{items: make(candidateHeap, 0), ids: make(map[string]struct{})}
	heap.Init(&q.items)
	return q
}

func (q *StablePriorityQueue) Add(candidate Candidate) error {
	if strings.TrimSpace(candidate.ID) == "" {
		return errors.New("candidate ID must not be blank")
	}
	if _, exists := q.ids[candidate.ID]; exists {
		return errors.New("duplicate candidate ID: " + candidate.ID)
	}
	q.ids[candidate.ID] = struct{}{}
	heap.Push(&q.items, candidate)
	return nil
}

func (q *StablePriorityQueue) Pop() (Candidate, bool) {
	if len(q.items) == 0 {
		return Candidate{}, false
	}
	candidate := heap.Pop(&q.items).(Candidate)
	delete(q.ids, candidate.ID)
	return candidate, true
}

func (q *StablePriorityQueue) Len() int { return len(q.items) }

func TopK(candidates []Candidate, limit int) ([]Candidate, error) {
	if limit < 0 {
		return nil, errors.New("limit must not be negative")
	}
	seen := make(map[string]struct{}, len(candidates))
	best := make(candidateHeap, 0, min(limit, len(candidates)))
	worstFirst := &worstCandidateHeap{items: &best}
	heap.Init(worstFirst)
	for _, candidate := range candidates {
		if strings.TrimSpace(candidate.ID) == "" {
			return nil, errors.New("candidate ID must not be blank")
		}
		if _, exists := seen[candidate.ID]; exists {
			return nil, errors.New("duplicate candidate ID: " + candidate.ID)
		}
		seen[candidate.ID] = struct{}{}
		if limit == 0 {
			continue
		}
		if len(best) < limit {
			heap.Push(worstFirst, candidate)
			continue
		}
		if candidateBetter(candidate, best[0]) {
			best[0] = candidate
			heap.Fix(worstFirst, 0)
		}
	}
	result := append([]Candidate(nil), best...)
	sort.Slice(result, func(i, j int) bool { return candidateBetter(result[i], result[j]) })
	return result, nil
}

func candidateBetter(left, right Candidate) bool {
	if left.Score != right.Score {
		return left.Score > right.Score
	}
	return left.ID < right.ID
}

type worstCandidateHeap struct{ items *candidateHeap }

func (h worstCandidateHeap) Len() int { return len(*h.items) }
func (h worstCandidateHeap) Less(i, j int) bool {
	left, right := (*h.items)[i], (*h.items)[j]
	if left.Score != right.Score {
		return left.Score < right.Score
	}
	return left.ID > right.ID
}
func (h worstCandidateHeap) Swap(i, j int) {
	(*h.items)[i], (*h.items)[j] = (*h.items)[j], (*h.items)[i]
}
func (h *worstCandidateHeap) Push(value any) { *h.items = append(*h.items, value.(Candidate)) }
func (h *worstCandidateHeap) Pop() any {
	old := *h.items
	last := old[len(old)-1]
	*h.items = old[:len(old)-1]
	return last
}

func BalancedDelimiters(tokens []string) (bool, error) {
	closingFor := map[string]string{"(": ")", "[": "]", "{": "}"}
	openingFor := map[string]string{")": "(", "]": "[", "}": "{"}
	stack := make([]string, 0)
	for _, token := range tokens {
		if _, isOpening := closingFor[token]; isOpening {
			stack = append(stack, token)
			continue
		}
		opening, isClosing := openingFor[token]
		if !isClosing {
			return false, errors.New("unsupported delimiter: " + token)
		}
		if len(stack) == 0 || stack[len(stack)-1] != opening {
			return false, nil
		}
		stack = stack[:len(stack)-1]
	}
	return len(stack) == 0, nil
}

func PreorderIDs(root *TreeNode) ([]string, error) {
	ordered := make([]string, 0)
	active := make(map[*TreeNode]bool)
	visited := make(map[*TreeNode]bool)
	ids := make(map[string]bool)
	var visit func(*TreeNode) error
	visit = func(node *TreeNode) error {
		if node == nil || strings.TrimSpace(node.ID) == "" {
			return errors.New("tree node requires a non-blank ID")
		}
		if active[node] {
			return errors.New("cycle detected at node: " + node.ID)
		}
		if visited[node] || ids[node.ID] {
			return errors.New("node appears more than once: " + node.ID)
		}
		active[node] = true
		visited[node] = true
		ids[node.ID] = true
		ordered = append(ordered, node.ID)
		for _, child := range node.Children {
			if err := visit(child); err != nil {
				return err
			}
		}
		delete(active, node)
		return nil
	}
	if err := visit(root); err != nil {
		return nil, err
	}
	return ordered, nil
}

func TopologicalOrder(nodes []string, edges [][2]string) ([]string, error) {
	adjacency := make(map[string][]string, len(nodes))
	indegree := make(map[string]int, len(nodes))
	for _, node := range nodes {
		if strings.TrimSpace(node) == "" {
			return nil, errors.New("node ID must not be blank")
		}
		if _, exists := indegree[node]; exists {
			return nil, errors.New("duplicate node ID: " + node)
		}
		adjacency[node] = nil
		indegree[node] = 0
	}
	seenEdges := make(map[[2]string]struct{}, len(edges))
	for _, edge := range edges {
		if _, exists := indegree[edge[0]]; !exists {
			return nil, errors.New("edge references an unknown node")
		}
		if _, exists := indegree[edge[1]]; !exists {
			return nil, errors.New("edge references an unknown node")
		}
		if _, exists := seenEdges[edge]; exists {
			return nil, errors.New("duplicate dependency edge")
		}
		seenEdges[edge] = struct{}{}
		adjacency[edge[0]] = append(adjacency[edge[0]], edge[1])
		indegree[edge[1]]++
	}
	ready := make([]string, 0, len(nodes))
	for _, node := range nodes {
		if indegree[node] == 0 {
			ready = append(ready, node)
		}
	}
	result := make([]string, 0, len(nodes))
	for cursor := 0; cursor < len(ready); cursor++ {
		node := ready[cursor]
		result = append(result, node)
		for _, dependent := range adjacency[node] {
			indegree[dependent]--
			if indegree[dependent] == 0 {
				ready = append(ready, dependent)
			}
		}
	}
	if len(result) != len(nodes) {
		return nil, errors.New("dependency graph contains a cycle")
	}
	return result, nil
}

func SortedCandidates(candidates []Candidate) ([]Candidate, error) {
	copyOfCandidates := append([]Candidate(nil), candidates...)
	ids := make(map[string]bool, len(copyOfCandidates))
	for _, candidate := range copyOfCandidates {
		if strings.TrimSpace(candidate.ID) == "" {
			return nil, errors.New("candidate requires a non-blank ID")
		}
		if ids[candidate.ID] {
			return nil, errors.New("duplicate candidate ID: " + candidate.ID)
		}
		ids[candidate.ID] = true
	}
	sort.Slice(copyOfCandidates, func(i, j int) bool {
		if copyOfCandidates[i].Score != copyOfCandidates[j].Score {
			return copyOfCandidates[i].Score > copyOfCandidates[j].Score
		}
		return copyOfCandidates[i].ID < copyOfCandidates[j].ID
	})
	return copyOfCandidates, nil
}

func main() {
	waiting, _ := NewBoundedQueue(2)
	fmt.Println("enqueue T-01:", waiting.Enqueue("T-01"))
	fmt.Println("enqueue T-02:", waiting.Enqueue("T-02"))
	fmt.Println("enqueue T-03:", waiting.Enqueue("T-03"))
	item, _ := waiting.Dequeue()
	fmt.Println("dequeue:", item)

	candidates := []Candidate{{ID: "P-C", Score: 4}, {ID: "P-B", Score: 7}, {ID: "P-A", Score: 7}}
	result, _ := TopK(candidates, 2)
	fmt.Printf("top-2: %s, %s\n", result[0].ID, result[1].ID)
	sorted, _ := SortedCandidates(candidates)
	fmt.Printf("sorted: %s, %s, %s\n", sorted[0].ID, sorted[1].ID, sorted[2].ID)
	nested, _ := BalancedDelimiters([]string{"(", "[", "]", ")"})
	fmt.Println("nested delimiters:", nested)
	tree := &TreeNode{ID: "root", Children: []*TreeNode{{ID: "A", Children: []*TreeNode{{ID: "A-1"}}}, {ID: "B"}}}
	preorder, _ := PreorderIDs(tree)
	fmt.Println("tree preorder:", strings.Join(preorder, ", "))
	workflow, err := TopologicalOrder(
		[]string{"ingest", "retrieve", "policy", "draft", "review"},
		[][2]string{{"ingest", "retrieve"}, {"retrieve", "draft"}, {"policy", "draft"}, {"draft", "review"}},
	)
	if err != nil {
		panic(err)
	}
	fmt.Println("workflow order:", strings.Join(workflow, ", "))
}
