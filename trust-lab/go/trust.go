package main

import (
	"errors"
	"fmt"
	"regexp"
	"strings"
)

var ticketOwners = map[string]string{"T-001": "user-100", "T-002": "user-200"}
var proposalActions = map[string]bool{"draft_reply": true, "prepare_refund": true}
var uuidPattern = regexp.MustCompile(`(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`)
var logStages = map[string]bool{"authorization": true, "provider": true, "database": true, "network": true}
var logResults = map[string]bool{"ok": true, "timeout": true, "rejected": true, "error": true}

type Proposal struct {
	TicketID string `json:"ticket_id"`
	Action   string `json:"action"`
	Reason   string `json:"reason"`
}

type SafeLog struct {
	RequestID string `json:"request_id"`
	Stage     string `json:"stage"`
	Result    string `json:"result"`
	ElapsedMS int    `json:"elapsed_ms"`
}

func proposalTargetsOwnedTicket(authenticatedSubject string, proposal Proposal, owners map[string]string) bool {
	if strings.TrimSpace(authenticatedSubject) == "" {
		return false
	}
	owner, exists := owners[proposal.TicketID]
	return exists && owner == authenticatedSubject
}

func proposalIsAllowed(authenticatedSubject string, proposal Proposal, owners map[string]string) bool {
	return proposalTargetsOwnedTicket(authenticatedSubject, proposal, owners) && proposalActions[proposal.Action]
}

func buildSafeLog(requestID, stage, result string, elapsedMS int) (SafeLog, error) {
	if !uuidPattern.MatchString(requestID) {
		return SafeLog{}, errors.New("request_id must match the UUID format")
	}
	if !logStages[stage] || !logResults[result] {
		return SafeLog{}, errors.New("stage or result is not an allowed log value")
	}
	if elapsedMS < 0 || elapsedMS > 60000 {
		return SafeLog{}, errors.New("elapsed_ms must be between 0 and 60000")
	}
	return SafeLog{RequestID: strings.ToLower(requestID), Stage: stage, Result: result, ElapsedMS: elapsedMS}, nil
}

func main() {
	log, err := buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", 340)
	if err != nil {
		panic(err)
	}
	fmt.Printf("request_id=%s stage=%s result=%s elapsed_ms=%d\n", log.RequestID, log.Stage, log.Result, log.ElapsedMS)
}
