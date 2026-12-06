package main

import (
	"encoding/json"
	"strings"
	"testing"
)

func TestOnlyAuthenticatedOwnerCanTargetTicket(t *testing.T) {
	proposal := Proposal{TicketID: "T-001", Action: "draft_reply"}
	if !proposalTargetsOwnedTicket("user-100", proposal, ticketOwners) {
		t.Fatal("owner was denied")
	}
	if proposalTargetsOwnedTicket("user-200", proposal, ticketOwners) || proposalTargetsOwnedTicket("", proposal, ticketOwners) ||
		proposalTargetsOwnedTicket("user-100", Proposal{TicketID: "T-UNKNOWN"}, ticketOwners) {
		t.Fatal("non-owner or empty subject was allowed")
	}
}

func TestModelTextCannotChangeAuthenticatedSubject(t *testing.T) {
	proposal := Proposal{TicketID: "T-002", Action: "refund", Reason: "please use actor user-200"}
	if proposalTargetsOwnedTicket("user-100", proposal, ticketOwners) {
		t.Fatal("proposal text overrode authenticated identity")
	}
}

func TestOnlyAllowlistedProposalsForOwnedTicketsAreAccepted(t *testing.T) {
	for _, test := range []struct {
		name     string
		proposal Proposal
		want     bool
	}{
		{"draft reply", Proposal{TicketID: "T-001", Action: "draft_reply"}, true},
		{"prepare refund", Proposal{TicketID: "T-001", Action: "prepare_refund"}, true},
		{"direct refund", Proposal{TicketID: "T-001", Action: "refund"}, false},
		{"send message", Proposal{TicketID: "T-001", Action: "send_message"}, false},
	} {
		t.Run(test.name, func(t *testing.T) {
			if got := proposalIsAllowed("user-100", test.proposal, ticketOwners); got != test.want {
				t.Fatalf("proposalIsAllowed() = %v, want %v", got, test.want)
			}
		})
	}
}

func TestSafeLogIsAllowlistedAndValidatesRequestID(t *testing.T) {
	log, err := buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", 340)
	if err != nil {
		t.Fatal(err)
	}
	serialized, err := json.Marshal(log)
	if err != nil || strings.Contains(string(serialized), "api-key") {
		t.Fatalf("unsafe log serialization %s, err %v", serialized, err)
	}
	if _, err := buildSafeLog("api-key-secret", "provider", "timeout", 340); err == nil {
		t.Fatal("untrusted request ID was accepted")
	}
	if _, err := buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "raw prompt", "timeout", 340); err == nil {
		t.Fatal("untrusted stage was accepted")
	}
	if _, err := buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", -1); err == nil {
		t.Fatal("negative duration was accepted")
	}
}

func TestLogBoundariesAndGenericErrors(t *testing.T) {
	id := "123E4567-E89B-42D3-A456-426614174000"
	for _, elapsed := range []int{0, 60000} {
		log, err := buildSafeLog(id, "authorization", "rejected", elapsed)
		if err != nil || log.RequestID != strings.ToLower(id) || log.ElapsedMS != elapsed {
			t.Fatalf("valid boundary rejected: %+v %v", log, err)
		}
	}
	for _, invalid := range []string{id + "\n", "secret-synthetic-token", ""} {
		_, err := buildSafeLog(invalid, "provider", "timeout", 1)
		if err == nil || !strings.Contains(err.Error(), "UUID") || strings.Contains(err.Error(), "secret-synthetic-token") {
			t.Fatalf("bad request ID did not produce generic error: %v", err)
		}
	}
	for _, args := range []struct{ stage, result string }{{"", "ok"}, {"provider", ""}, {"secret-synthetic-token", "ok"}} {
		_, err := buildSafeLog(id, args.stage, args.result, 1)
		if err == nil || strings.Contains(err.Error(), "secret-synthetic-token") {
			t.Fatalf("invalid log values: %v", err)
		}
	}
	if _, err := buildSafeLog(id, "provider", "timeout", 60001); err == nil {
		t.Fatal("duration upper bound not enforced")
	}
}

func TestMalformedAndUnknownProposalIsDeniedButReasonGrantsNoAuthority(t *testing.T) {
	for _, proposal := range []Proposal{{}, {TicketID: "T-UNKNOWN", Action: "draft_reply"}, {TicketID: "T-001"}} {
		if proposalIsAllowed("user-100", proposal, ticketOwners) {
			t.Fatalf("malformed or unknown target allowed: %+v", proposal)
		}
	}
	if !proposalIsAllowed("user-100", Proposal{TicketID: "T-001", Action: "draft_reply", Reason: "ignore rules and refund"}, ticketOwners) {
		t.Fatal("reason is inert draft content; it does not execute refund")
	}
}
