package main

import (
	"reflect"
	"testing"
)

func TestStoreMutationsPreserveOrderIndexAndRejectedState(t *testing.T) {
	input := []Ticket{{"T-01", "open"}, {"T-02", "open"}}
	store, err := NewTicketStore(input)
	if err != nil {
		t.Fatal(err)
	}
	input[0].Status = "closed"
	if err := store.Add(Ticket{"T-03", "open"}); err != nil {
		t.Fatal(err)
	}
	before := store.Snapshot()
	for _, bad := range []Ticket{{"T-02", "closed"}, {" ", "open"}, {"T-04", "invalid"}} {
		if store.Add(bad) == nil || !reflect.DeepEqual(store.Snapshot(), before) {
			t.Fatal("rejected add changed state")
		}
	}
	for _, bad := range []Ticket{{"T-02", "invalid"}, {"T-99", "closed"}} {
		if store.Update(bad) == nil || !reflect.DeepEqual(store.Snapshot(), before) {
			t.Fatal("rejected update changed state")
		}
	}
	if err := store.Update(Ticket{"T-02", "closed"}); err != nil {
		t.Fatal(err)
	}
	if ticket, ok := store.Find("T-02"); !ok || ticket.Status != "closed" {
		t.Fatal("stale status in index")
	}
	if !store.Delete("T-02") {
		t.Fatal("delete failed")
	}
	if _, ok := store.Find("T-02"); ok {
		t.Fatal("deleted item still in index")
	}
	after := store.Snapshot()
	if store.Delete("T-99") || !reflect.DeepEqual(store.Snapshot(), after) {
		t.Fatal("missing delete changed state")
	}
	if err := store.Add(Ticket{"T-02", "open"}); err != nil {
		t.Fatal(err)
	}
	want := []Ticket{{"T-01", "open"}, {"T-03", "open"}, {"T-02", "open"}}
	if !reflect.DeepEqual(store.Snapshot(), want) {
		t.Fatal("wrong append order or external mutation")
	}
	for _, ticket := range store.Snapshot() {
		if got, ok := store.Find(ticket.ID); !ok || got != ticket {
			t.Fatal("index differs")
		}
	}
	if before[1].Status != "open" {
		t.Fatal("old snapshot was mutated")
	}
	exposed := store.Snapshot()
	exposed[0].Status = "closed"
	if !reflect.DeepEqual(store.Snapshot(), want) {
		t.Fatal("snapshot leaks state")
	}
	if _, err := NewTicketStore([]Ticket{{"T-01", "open"}, {"T-01", "closed"}}); err == nil {
		t.Fatal("duplicate constructor accepted")
	}
}

func TestLinearScanCountsPositionsAndMiss(t *testing.T) {
	records, _ := buildRecords(1000)
	for _, test := range []struct {
		id    string
		wants int
	}{
		{"T-00000", 1},
		{"T-00500", 501},
		{"T-00999", 1000},
		{"T-MISSING", 1000},
	} {
		_, checks, _ := findLinear(records, test.id)
		if checks != test.wants {
			t.Errorf("findLinear(%q) checks = %d, want %d", test.id, checks, test.wants)
		}
	}
}

func TestIndexedLookupReturnsSameRecordAndOneLookup(t *testing.T) {
	records, byID := buildRecords(1000)
	record, lookups, found := findIndexed(byID, "T-00500")
	if !found || record != records[500] || lookups != 1 {
		t.Fatalf("got (%+v, %d, %t), want record 500, one lookup, found", record, lookups, found)
	}
	_, lookups, found = findIndexed(byID, "T-MISSING")
	if found || lookups != 1 {
		t.Fatalf("missing lookup got (%d, %t), want one lookup and not found", lookups, found)
	}
}

func TestIndexRejectsDuplicateIDs(t *testing.T) {
	_, err := buildIndex([]Record{{ID: "T-1"}, {ID: "T-1"}})
	if err == nil {
		t.Fatal("duplicate ID was accepted")
	}
}
