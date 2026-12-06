import re
import uuid


TICKET_OWNERS = {"T-001": "user-100", "T-002": "user-200"}
PROPOSAL_ACTIONS = {"draft_reply", "prepare_refund"}
LOG_STAGES = {"authorization", "provider", "database", "network"}
LOG_RESULTS = {"ok", "timeout", "rejected", "error"}
UUID_PATTERN = re.compile(r"^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$", re.IGNORECASE)


def proposal_targets_owned_ticket(authenticated_subject, proposal, ticket_owners=TICKET_OWNERS):
    if not isinstance(authenticated_subject, str) or not authenticated_subject.strip():
        return False
    if not isinstance(proposal, dict):
        return False
    ticket_id = proposal.get("ticket_id")
    if not isinstance(ticket_id, str):
        return False
    return ticket_owners.get(ticket_id) == authenticated_subject


def proposal_is_allowed(authenticated_subject, proposal, ticket_owners=TICKET_OWNERS):
    if not isinstance(proposal, dict) or set(proposal) - {"ticket_id", "action", "reason"}:
        return False
    if not proposal_targets_owned_ticket(authenticated_subject, proposal, ticket_owners):
        return False
    action = proposal.get("action")
    return isinstance(action, str) and action in PROPOSAL_ACTIONS


def build_safe_log(request_id, stage, result, elapsed_ms):
    if not isinstance(request_id, str) or not UUID_PATTERN.fullmatch(request_id):
        raise ValueError("request_id must match the UUID format")
    uuid.UUID(request_id)
    if not isinstance(stage, str) or not isinstance(result, str) or stage not in LOG_STAGES or result not in LOG_RESULTS:
        raise ValueError("stage or result is not an allowed log value")
    if not isinstance(elapsed_ms, int) or isinstance(elapsed_ms, bool) or not 0 <= elapsed_ms <= 60000:
        raise ValueError("elapsed_ms must be between 0 and 60000")
    return {"request_id": request_id.lower(), "stage": stage, "result": result, "elapsed_ms": elapsed_ms}
