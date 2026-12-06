import { pathToFileURL } from "node:url";

export const ticketOwners = new Map([["T-001", "user-100"], ["T-002", "user-200"]]);
const proposalActions = new Set(["draft_reply", "prepare_refund"]);
const logStages = new Set(["authorization", "provider", "database", "network"]);
const logResults = new Set(["ok", "timeout", "rejected", "error"]);
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export function proposalTargetsOwnedTicket(authenticatedSubject, proposal, owners = ticketOwners) {
  if (typeof authenticatedSubject !== "string" || authenticatedSubject.trim() === "") return false;
  if (!proposal || typeof proposal !== "object" || Array.isArray(proposal)
    || !Object.hasOwn(proposal, 'ticket_id') || typeof proposal.ticket_id !== "string") return false;
  return owners.get(proposal.ticket_id) === authenticatedSubject;
}

export function proposalIsAllowed(authenticatedSubject, proposal, owners = ticketOwners) {
  return proposalTargetsOwnedTicket(authenticatedSubject, proposal, owners)
    && Object.hasOwn(proposal, 'action')
    && proposalActions.has(proposal.action)
    && Object.keys(proposal).every((key) => ["ticket_id", "action", "reason"].includes(key));
}

export function buildSafeLog(requestId, stage, result, elapsedMs) {
  if (typeof requestId !== "string" || requestId.length !== 36 || !uuidPattern.test(requestId)) {
    throw new TypeError("request_id must match the UUID format");
  }
  if (!logStages.has(stage) || !logResults.has(result)) throw new TypeError("stage or result is not an allowed log value");
  if (!Number.isInteger(elapsedMs) || elapsedMs < 0 || elapsedMs > 60000) {
    throw new TypeError("elapsed_ms must be between 0 and 60000");
  }
  return { request_id: requestId.toLowerCase(), stage, result, elapsed_ms: elapsedMs };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  process.stdout.write(`${JSON.stringify(buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", 340))}\n`);
}
