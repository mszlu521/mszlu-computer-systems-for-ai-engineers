import java.util.List;
import java.util.Map;

public final class LookupLabTest {
    private LookupLabTest() {}

    public static void main(String[] args) {
        storeMutations();
        List<LookupLab.Ticket> records = LookupLab.buildRecords(1000);
        check(LookupLab.findLinear(records, "T-00000").operations() == 1, "first item checks one record");
        check(LookupLab.findLinear(records, "T-00500").operations() == 501, "middle item checks 501 records");
        check(LookupLab.findLinear(records, "T-00999").operations() == 1000, "last item checks all records");
        check(LookupLab.findLinear(records, "T-MISSING").operations() == 1000, "missing item checks all records");

        Map<String, LookupLab.Ticket> index = LookupLab.buildIndex(records);
        check(LookupLab.findIndexed(index, "T-00500").ticket() == records.get(500), "index returns same ticket");
        check(LookupLab.findIndexed(index, "T-00500").operations() == 1, "index performs one map lookup");
        check(LookupLab.findIndexed(index, "T-MISSING").ticket() == null, "missing key is absent");

        boolean duplicateRejected = false;
        try {
            LookupLab.buildIndex(List.of(new LookupLab.Ticket("T-1"), new LookupLab.Ticket("T-1")));
        } catch (IllegalArgumentException expected) {
            duplicateRejected = true;
        }
        check(duplicateRejected, "duplicate IDs are rejected");
        System.out.println("LookupLabTest: all checks passed");
    }

    private static void storeMutations() {
        var input = new java.util.ArrayList<>(List.of(new LookupLab.Entry("T-01", "open"), new LookupLab.Entry("T-02", "open")));
        var store = new LookupLab.TicketStore(input);
        input.clear();
        store.add(new LookupLab.Entry("T-03", "open"));
        var before = store.snapshot();
        for (var bad : List.of(new LookupLab.Entry("T-02", "closed"), new LookupLab.Entry(" ", "open"), new LookupLab.Entry("T-04", "invalid"))) {
            rejects(() -> store.add(bad));
            check(store.snapshot().equals(before), "rejected add leaves state unchanged");
        }
        rejects(() -> store.update(new LookupLab.Entry("T-02", "invalid")));
        rejects(() -> store.update(new LookupLab.Entry("T-99", "closed")));
        check(store.snapshot().equals(before), "rejected updates leave state unchanged");
        store.update(new LookupLab.Entry("T-02", "closed"));
        check(store.find("T-02").status().equals("closed"), "index updates status");
        check(store.delete("T-02") && store.find("T-02") == null, "deleted item removed from index");
        var after = store.snapshot();
        check(!store.delete("T-99") && store.snapshot().equals(after), "absent delete is a no-op");
        store.add(new LookupLab.Entry("T-02", "open"));
        check(store.snapshot().stream().map(LookupLab.Entry::id).toList().equals(List.of("T-01", "T-03", "T-02")), "re-add appends at end");
        for (var ticket : store.snapshot()) check(store.find(ticket.id()).equals(ticket), "list/index agree");
        check(before.stream().allMatch(t -> t.status().equals("open")), "old snapshot unchanged");
        try { store.snapshot().clear(); throw new AssertionError("snapshot is mutable"); }
        catch (UnsupportedOperationException expected) { /* snapshot is immutable */ }
        rejects(() -> new LookupLab.TicketStore(List.of(new LookupLab.Entry("T-01", "open"), new LookupLab.Entry("T-01", "closed"))));
    }

    private static void rejects(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("invalid mutation was accepted");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
