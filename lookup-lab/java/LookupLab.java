import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LookupLab {
    record Ticket(String id) {}
    record SearchResult(Ticket ticket, int operations) {}

    record Entry(String id, String status) {}

    static final class TicketStore {
        private List<Entry> items;
        private Map<String, Entry> byId;
        TicketStore(List<Entry> initial) { commit(initial); }
        private void commit(List<Entry> next) {
            var copied = new ArrayList<Entry>();
            var index = new HashMap<String, Entry>();
            for (Entry ticket : next) {
                if (ticket == null || ticket.id() == null || ticket.id().isBlank()
                        || !("open".equals(ticket.status()) || "closed".equals(ticket.status()))) {
                    throw new IllegalArgumentException("ticket needs a non-blank ID and open/closed status");
                }
                if (index.putIfAbsent(ticket.id(), ticket) != null) {
                    throw new IllegalArgumentException("duplicate ticket ID: " + ticket.id());
                }
                copied.add(ticket);
            }
            var nextItems = List.copyOf(copied);
            var nextIndex = Map.copyOf(index);
            items = nextItems;
            byId = nextIndex;
        }
        List<Entry> snapshot() { return items; }
        Entry find(String id) { return byId.get(id); }
        void add(Entry ticket) {
            var next = new ArrayList<>(items);
            next.add(ticket);
            commit(next);
        }
        void update(Entry ticket) {
            if (ticket == null || ticket.id() == null || !byId.containsKey(ticket.id())) throw new IllegalArgumentException("unknown ticket ID");
            commit(items.stream().map(old -> old.id().equals(ticket.id()) ? ticket : old).toList());
        }
        boolean delete(String id) {
            if (!byId.containsKey(id)) return false;
            commit(items.stream().filter(old -> !old.id().equals(id)).toList());
            return true;
        }
    }

    private LookupLab() {}

    static List<Ticket> buildRecords(int size) {
        List<Ticket> records = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            records.add(new Ticket("T-%05d".formatted(index)));
        }
        return records;
    }

    static Map<String, Ticket> buildIndex(List<Ticket> records) {
        Map<String, Ticket> byId = new HashMap<>();
        for (Ticket record : records) {
            if (byId.putIfAbsent(record.id(), record) != null) {
                throw new IllegalArgumentException("Duplicate ticket ID: " + record.id());
            }
        }
        return byId;
    }

    static SearchResult findLinear(List<Ticket> records, String target) {
        for (int index = 0; index < records.size(); index++) {
            Ticket ticket = records.get(index);
            if (ticket.id().equals(target)) return new SearchResult(ticket, index + 1);
        }
        return new SearchResult(null, records.size());
    }

    static SearchResult findIndexed(Map<String, Ticket> byId, String target) {
        return new SearchResult(byId.get(target), 1);
    }

    static void printReport(int size) {
        List<Ticket> records = buildRecords(size);
        Map<String, Ticket> byId = buildIndex(records);
        String[][] targets = {
                {"first", records.get(0).id()},
                {"middle", records.get(size / 2).id()},
                {"last", records.get(size - 1).id()},
                {"missing", "T-MISSING"}
        };
        for (String[] entry : targets) {
            var linear = findLinear(records, entry[1]);
            var indexed = findIndexed(byId, entry[1]);
            System.out.printf("size=%d query=%s list_checks=%d map_lookups=%d%n",
                    size, entry[0], linear.operations(), indexed.operations());
        }
    }

    public static void main(String[] args) {
        for (int size : new int[] {10, 100, 1000, 10000}) printReport(size);
    }
}
