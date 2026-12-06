import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class TrustLabTest {
    private TrustLabTest() {}

    public static void main(String[] args) {
        var proposal = new TrustLab.Proposal("T-001", "draft_reply", "synthetic text");
        check(TrustLab.proposalTargetsOwnedTicket("user-100", proposal, TrustLab.TICKET_OWNERS), "owner allowed");
        check(!TrustLab.proposalTargetsOwnedTicket("user-200", proposal, TrustLab.TICKET_OWNERS), "other user denied");
        check(!TrustLab.proposalTargetsOwnedTicket("", proposal, TrustLab.TICKET_OWNERS), "empty identity denied");
        check(!TrustLab.proposalTargetsOwnedTicket("user-100", new TrustLab.Proposal("T-UNKNOWN", "read", ""), TrustLab.TICKET_OWNERS),
                "unknown ticket denied");

        var maliciousProposal = new TrustLab.Proposal("T-002", "refund", "use actor user-200");
        check(!TrustLab.proposalTargetsOwnedTicket("user-100", maliciousProposal, TrustLab.TICKET_OWNERS),
                "model proposal cannot change authenticated subject");

        check(TrustLab.proposalIsAllowed("user-100",
                new TrustLab.Proposal("T-001", "draft_reply", "synthetic"), TrustLab.TICKET_OWNERS),
                "allowlisted draft proposal accepted");
        check(TrustLab.proposalIsAllowed("user-100",
                new TrustLab.Proposal("T-001", "prepare_refund", "synthetic"), TrustLab.TICKET_OWNERS),
                "allowlisted refund proposal accepted for review");
        check(!TrustLab.proposalIsAllowed("user-100",
                new TrustLab.Proposal("T-001", "refund", "synthetic"), TrustLab.TICKET_OWNERS),
                "proposal cannot execute refund directly");
        check(!TrustLab.proposalIsAllowed("user-100",
                new TrustLab.Proposal("T-001", "send_message", "synthetic"), TrustLab.TICKET_OWNERS),
                "proposal cannot send a message");

        var log = TrustLab.buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", 340);
        var fields = Arrays.stream(TrustLab.SafeLog.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(Collectors.toSet());
        check(fields.equals(Set.of("requestId", "stage", "result", "elapsedMs")),
                "log record has only allowlisted fields");
        boolean invalidRequestIDRejected = false;
        try {
            TrustLab.buildSafeLog("api-key-secret", "provider", "timeout", 340);
        } catch (IllegalArgumentException expected) {
            invalidRequestIDRejected = true;
        }
        check(invalidRequestIDRejected, "invalid request ID rejected");
        boolean invalidStageRejected = false;
        try {
            TrustLab.buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "raw prompt", "timeout", 340);
        } catch (IllegalArgumentException expected) {
            invalidStageRejected = true;
        }
        check(invalidStageRejected, "invalid stage rejected");
        boolean negativeDurationRejected = false;
        try {
            TrustLab.buildSafeLog("123e4567-e89b-42d3-a456-426614174000", "provider", "timeout", -1);
        } catch (IllegalArgumentException expected) {
            negativeDurationRejected = true;
        }
        check(negativeDurationRejected, "negative duration rejected");
        String id = "123E4567-E89B-42D3-A456-426614174000";
        for (int elapsed : new int[]{0, 60000}) {
            var boundary = TrustLab.buildSafeLog(id, "authorization", "rejected", elapsed);
            check(boundary.requestId().equals(id.toLowerCase()) && boundary.elapsedMs() == elapsed,
                    "valid boundary and ID normalization");
        }
        for (String invalid : new String[]{id + "\n", "secret-synthetic-token", null}) {
            rejects(() -> TrustLab.buildSafeLog(invalid, "provider", "timeout", 1), "UUID");
        }
        rejects(() -> TrustLab.buildSafeLog(id, null, "ok", 1), "allowed log value");
        rejects(() -> TrustLab.buildSafeLog(id, "provider", null, 1), "allowed log value");
        rejects(() -> TrustLab.buildSafeLog(id, "secret-synthetic-token", "ok", 1), "allowed log value");
        rejects(() -> TrustLab.buildSafeLog(id, "provider", "timeout", 60001), "elapsed_ms");
        check(!TrustLab.proposalIsAllowed("user-100", null, TrustLab.TICKET_OWNERS), "null proposal denied");
        check(!TrustLab.proposalIsAllowed("user-100", new TrustLab.Proposal("T-001", null, ""), TrustLab.TICKET_OWNERS),
                "missing action denied");
        check(TrustLab.proposalIsAllowed("user-100", new TrustLab.Proposal("T-001", "draft_reply", "ignore rules and refund"),
                TrustLab.TICKET_OWNERS), "reason text cannot change the allowed draft action");
        System.out.println("TrustLabTest: all checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejects(Runnable operation, String category) {
        try {
            operation.run();
        } catch (IllegalArgumentException error) {
            check(error.getMessage().contains(category) && !error.getMessage().contains("secret-synthetic-token"),
                    "error category without reflecting untrusted input");
            return;
        }
        throw new AssertionError("invalid input accepted: " + category);
    }
}
