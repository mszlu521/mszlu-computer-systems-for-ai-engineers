package main

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"strings"
)

type Record struct {
	ID string `json:"id"`
}

type Ticket struct{ ID, Status string }
type TicketStore struct {
	items []Ticket
	byID  map[string]Ticket
}

func NewTicketStore(initial []Ticket) (*TicketStore, error) {
	store := &TicketStore{}
	if err := store.commit(initial); err != nil {
		return nil, err
	}
	return store, nil
}

func (s *TicketStore) commit(next []Ticket) error {
	items := append([]Ticket{}, next...)
	index := make(map[string]Ticket, len(items))
	for _, ticket := range items {
		if strings.TrimSpace(ticket.ID) == "" || (ticket.Status != "open" && ticket.Status != "closed") {
			return errors.New("ticket needs a non-blank ID and open/closed status")
		}
		if _, exists := index[ticket.ID]; exists {
			return errors.New("duplicate ticket ID: " + ticket.ID)
		}
		index[ticket.ID] = ticket
	}
	s.items, s.byID = items, index
	return nil
}

func (s *TicketStore) Snapshot() []Ticket            { return append([]Ticket{}, s.items...) }
func (s *TicketStore) Find(id string) (Ticket, bool) { t, ok := s.byID[id]; return t, ok }
func (s *TicketStore) Add(ticket Ticket) error {
	next := append(s.Snapshot(), ticket)
	return s.commit(next)
}
func (s *TicketStore) Update(ticket Ticket) error {
	if _, ok := s.byID[ticket.ID]; !ok {
		return errors.New("unknown ticket ID")
	}
	next := s.Snapshot()
	for i, old := range next {
		if old.ID == ticket.ID {
			next[i] = ticket
		}
	}
	return s.commit(next)
}
func (s *TicketStore) Delete(id string) bool {
	if _, ok := s.byID[id]; !ok {
		return false
	}
	next := make([]Ticket, 0, len(s.items)-1)
	for _, old := range s.items {
		if old.ID != id {
			next = append(next, old)
		}
	}
	if err := s.commit(next); err != nil {
		panic(err)
	} // existing valid entries only
	return true
}

type Result struct {
	Size       int    `json:"size"`
	Query      string `json:"query"`
	ListChecks int    `json:"list_checks"`
	MapLookups int    `json:"map_lookups"`
}

func buildRecords(size int) ([]Record, map[string]Record) {
	records := make([]Record, size)
	for index := range size {
		record := Record{ID: fmt.Sprintf("T-%05d", index)}
		records[index] = record
	}
	byID, err := buildIndex(records)
	if err != nil {
		panic(err)
	}
	return records, byID
}

func buildIndex(records []Record) (map[string]Record, error) {
	byID := make(map[string]Record, len(records))
	for _, record := range records {
		if _, exists := byID[record.ID]; exists {
			return nil, errors.New("duplicate ticket ID: " + record.ID)
		}
		byID[record.ID] = record
	}
	return byID, nil
}

func findLinear(records []Record, target string) (Record, int, bool) {
	for index, record := range records {
		if record.ID == target {
			return record, index + 1, true
		}
	}
	return Record{}, len(records), false
}

func findIndexed(byID map[string]Record, target string) (Record, int, bool) {
	record, found := byID[target]
	return record, 1, found
}

func report(size int) []Result {
	records, byID := buildRecords(size)
	targets := []struct{ label, id string }{
		{"first", records[0].ID},
		{"middle", records[size/2].ID},
		{"last", records[len(records)-1].ID},
		{"missing", "T-MISSING"},
	}
	results := make([]Result, 0, len(targets))
	for _, target := range targets {
		_, checks, _ := findLinear(records, target.id)
		_, lookups, _ := findIndexed(byID, target.id)
		results = append(results, Result{Size: size, Query: target.label, ListChecks: checks, MapLookups: lookups})
	}
	return results
}

func main() {
	encoder := json.NewEncoder(os.Stdout)
	for _, size := range []int{10, 100, 1000, 10000} {
		for _, result := range report(size) {
			if err := encoder.Encode(result); err != nil {
				panic(err)
			}
		}
	}
}
