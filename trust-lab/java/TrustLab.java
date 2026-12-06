import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TrustLab {
    static final Map<String, String> TICKET_OWNERS = Map.of("T-001", "user-100", "T-002", "user-200");
    static final Set<String> PROPOSAL_ACTIONS = Set.of("draft_reply", "prepare_refund");
    static final Set<String> LOG_STAGES = Set.of("authorization", "provider", "database", "network");
    static final Set<String> LOG_RESULTS = Set.of("ok", "timeout", "rejected", "error");

    private TrustLab() {}

    record Proposal(String ticketId, String action, String reason) {}
    record SafeLog(String requestId, String stage, String result, int elapsedMs) {}

    static boolean proposalTargetsOwnedTicket(String authenticatedSubject, Proposal proposal,
                                               Map<String, String> owners) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank() || proposal == null
                || proposal.ticketId() == null || proposal.ticketId().isBlank()) return false;
        return authenticatedSubject.equals(owners.get(proposal.ticketId()));
    }

    static boolean proposalIsAllowed(String authenticatedSubject, Proposal proposal,
                                     Map<String, String> owners) {
        return proposalTargetsOwnedTicket(authenticatedSubject, proposal, owners)
                && proposal.action() != null
                && PROPOSAL_ACTIONS.contains(proposal.action());
    }

    static SafeLog buildSafeLog(String requestId, String stage, String result, int elapsedMs) {
        if (requestId == null || !requestId.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")) {
            throw new IllegalArgumentException("request_id must match the UUID format");
        }
        try {
            UUID.fromString(requestId);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("request_id must match the UUID format", error);
        }
        if (stage == null || result == null || !LOG_STAGES.contains(stage) || !LOG_RESULTS.contains(result)) {
            throw new IllegalArgumentException("stage or result is not an allowed log value");
        }
        if (elapsedMs < 0 || elapsedMs > 60000) {
            throw new IllegalArgumentException("elapsed_ms must be between 0 and 60000");
        }
        return new SafeLog(requestId.toLowerCase(), stage, result, elapsedMs);
    }
}
