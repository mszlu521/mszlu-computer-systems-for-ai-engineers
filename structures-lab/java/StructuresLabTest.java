import java.util.List;

public final class StructuresLabTest {
    private StructuresLabTest() {}

    public static void main(String[] args) {
        longLivedQueueAndRedactionAndLargeTopK();
        queueRejectsOverflowAndPreservesFifo();
        queueRequiresPositiveCapacity();
        priorityQueueOrdersByScoreAndId();
        priorityQueueRejectsDuplicatePendingId();
        priorityQueueRejectsBlankId();
        topKIsLimitedAndDeterministic();
        topKHandlesTiesAndValidatesDiscardedCandidates();
        stackChecksNestedDelimiters();
        treePreorderRejectsRepeatedNodesAndCycles();
        sortingUsesTheSameOrderWithoutMutatingInput();
        workflowDependenciesHaveValidDeterministicOrder();
        workflowDependenciesRejectInvalidGraphs();
        System.out.println("StructuresLabTest: all checks passed");
    }

    private static void queueRejectsOverflowAndPreservesFifo() {
        var queue = new StructuresLab.BoundedQueue<String>(2);
        check(queue.enqueue("T-01"), "first enqueue accepted");
        check(queue.enqueue("T-02"), "second enqueue accepted");
        check(!queue.enqueue("T-03") && queue.size() == 2, "overflow rejected without changing queue");
        check("T-01".equals(queue.dequeue()), "queue is FIFO");
        check(queue.enqueue("T-03"), "dequeue frees one slot");
        check("T-02".equals(queue.dequeue()) && "T-03".equals(queue.dequeue()), "remaining FIFO order preserved");
        check(queue.dequeue() == null, "empty queue returns null");
    }

    private static void queueRequiresPositiveCapacity() {
        boolean rejected = false;
        try { new StructuresLab.BoundedQueue<>(0); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "zero capacity rejected");
    }

    private static void priorityQueueOrdersByScoreAndId() {
        var queue = new StructuresLab.StablePriorityQueue();
        queue.add(new StructuresLab.Candidate("P-C", 4));
        queue.add(new StructuresLab.Candidate("P-B", 7));
        queue.add(new StructuresLab.Candidate("P-A", 7));
        check("P-A".equals(queue.pop().id()), "score tie uses ascending ID");
        check("P-B".equals(queue.pop().id()) && "P-C".equals(queue.pop().id()), "score priority is descending");
        check(queue.pop() == null, "empty priority queue returns null");
    }

    private static void priorityQueueRejectsDuplicatePendingId() {
        var queue = new StructuresLab.StablePriorityQueue();
        queue.add(new StructuresLab.Candidate("P-A", 7));
        boolean rejected = false;
        try { queue.add(new StructuresLab.Candidate("P-A", 3)); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected && queue.pop().score() == 7, "duplicate rejection preserves the original candidate");
    }

    private static void priorityQueueRejectsBlankId() {
        var queue = new StructuresLab.StablePriorityQueue();
        boolean rejected = false;
        try { queue.add(new StructuresLab.Candidate("  ", 1)); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected && queue.size() == 0, "blank candidate ID rejected without changing queue");
    }

    private static void topKIsLimitedAndDeterministic() {
        var candidates = List.of(new StructuresLab.Candidate("P-C", 4), new StructuresLab.Candidate("P-B", 7), new StructuresLab.Candidate("P-A", 7));
        check(StructuresLab.topK(candidates, 2).stream().map(StructuresLab.Candidate::id).toList().equals(List.of("P-A", "P-B")), "topK returns ordered prefix");
        check(StructuresLab.topK(candidates, 0).isEmpty(), "zero limit returns empty list");
        boolean rejected = false;
        try { StructuresLab.topK(candidates, -1); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "negative limit rejected");
    }

    private static void topKHandlesTiesAndValidatesDiscardedCandidates() {
        var candidates = List.of(new StructuresLab.Candidate("P-Z", 1), new StructuresLab.Candidate("P-C", 7),
                new StructuresLab.Candidate("P-B", 7), new StructuresLab.Candidate("P-A", 7), new StructuresLab.Candidate("P-X", 2));
        check(StructuresLab.topK(candidates, 2).stream().map(StructuresLab.Candidate::id).toList().equals(List.of("P-A", "P-B")), "bounded heap keeps best tie-ordered candidates");
        boolean duplicateRejected = false;
        try { StructuresLab.topK(List.of(new StructuresLab.Candidate("P-A", 10), new StructuresLab.Candidate("P-A", 1)), 1); }
        catch (IllegalArgumentException expected) { duplicateRejected = true; }
        check(duplicateRejected, "duplicate ID is rejected even after its score would be discarded");

        var larger = new java.util.ArrayList<StructuresLab.Candidate>();
        for (int index = 0; index < 257; index++) {
            larger.add(new StructuresLab.Candidate("P-%03d".formatted(index), (index * 37) % 11 - 5));
        }
        var ordered = StructuresLab.sortedCandidates(larger);
        for (int limit : List.of(0, 1, 2, 16, larger.size(), larger.size() + 5)) {
            var expected = ordered.subList(0, Math.min(limit, ordered.size()));
            check(StructuresLab.topK(larger, limit).equals(expected), "topK matches full sort for limit " + limit);
        }
    }

    private static void stackChecksNestedDelimiters() {
        check(StructuresLab.balancedDelimiters(List.of("(", "[", "]", ")")), "valid nesting accepted");
        check(!StructuresLab.balancedDelimiters(List.of("(", "[", ")", "]")), "crossed delimiters rejected");
        check(!StructuresLab.balancedDelimiters(List.of("(", "[")), "unclosed delimiter rejected");
        boolean rejected = false;
        try { StructuresLab.balancedDelimiters(List.of("word")); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "unknown token rejected");
    }

    private static void treePreorderRejectsRepeatedNodesAndCycles() {
        var root = new StructuresLab.TreeNode("root");
        var branch = new StructuresLab.TreeNode("A");
        branch.children.add(new StructuresLab.TreeNode("A-1"));
        root.children.add(branch);
        root.children.add(new StructuresLab.TreeNode("B"));
        check(StructuresLab.preorderIds(root).equals(List.of("root", "A", "A-1", "B")), "preorder visits parent before children");

        var duplicate = new StructuresLab.TreeNode("root");
        duplicate.children.add(new StructuresLab.TreeNode("A"));
        duplicate.children.add(new StructuresLab.TreeNode("A"));
        boolean duplicateRejected = false;
        try { StructuresLab.preorderIds(duplicate); }
        catch (IllegalArgumentException expected) { duplicateRejected = expected.getMessage().contains("appears more than once"); }
        check(duplicateRejected, "duplicate node ID rejected");

        var cycle = new StructuresLab.TreeNode("loop");
        cycle.children.add(cycle);
        boolean cycleRejected = false;
        try { StructuresLab.preorderIds(cycle); }
        catch (IllegalArgumentException expected) { cycleRejected = expected.getMessage().contains("cycle detected"); }
        check(cycleRejected, "cycle rejected");
    }

    private static void sortingUsesTheSameOrderWithoutMutatingInput() {
        var candidates = List.of(new StructuresLab.Candidate("P-C", 4), new StructuresLab.Candidate("P-B", 7), new StructuresLab.Candidate("P-A", 7));
        check(StructuresLab.sortedCandidates(candidates).stream().map(StructuresLab.Candidate::id).toList().equals(List.of("P-A", "P-B", "P-C")), "sort order matches priority queue");
        check(candidates.getFirst().id().equals("P-C"), "input order unchanged");
    }

    private static void workflowDependenciesHaveValidDeterministicOrder() {
        var nodes = List.of("ingest", "retrieve", "policy", "draft", "review");
        var dependencies = List.of(new StructuresLab.Dependency("ingest", "retrieve"),
                new StructuresLab.Dependency("retrieve", "draft"), new StructuresLab.Dependency("policy", "draft"),
                new StructuresLab.Dependency("draft", "review"));
        check(StructuresLab.topologicalOrder(nodes, dependencies)
                .equals(List.of("ingest", "policy", "retrieve", "draft", "review")), "workflow order respects every prerequisite");
    }

    private static void workflowDependenciesRejectInvalidGraphs() {
        boolean duplicateNode = false;
        try { StructuresLab.topologicalOrder(List.of("A", "A"), List.of()); }
        catch (IllegalArgumentException expected) { duplicateNode = expected.getMessage().contains("duplicate node ID"); }
        check(duplicateNode, "duplicate node rejected");

        boolean unknownNode = false;
        try { StructuresLab.topologicalOrder(List.of("A"), List.of(new StructuresLab.Dependency("A", "B"))); }
        catch (IllegalArgumentException expected) { unknownNode = expected.getMessage().contains("unknown node"); }
        check(unknownNode, "unknown dependency endpoint rejected");

        var duplicate = new StructuresLab.Dependency("A", "B");
        boolean duplicateEdge = false;
        try { StructuresLab.topologicalOrder(List.of("A", "B"), List.of(duplicate, duplicate)); }
        catch (IllegalArgumentException expected) { duplicateEdge = expected.getMessage().contains("duplicate dependency edge"); }
        check(duplicateEdge, "duplicate dependency edge rejected");

        var cycle = List.of(new StructuresLab.Dependency("A", "B"), new StructuresLab.Dependency("B", "C"),
                new StructuresLab.Dependency("C", "A"));
        boolean cycleRejected = false;
        try { StructuresLab.topologicalOrder(List.of("A", "B", "C"), cycle); }
        catch (IllegalArgumentException expected) { cycleRejected = expected.getMessage().contains("contains a cycle"); }
        check(cycleRejected, "cycle rejected");
    }

    private static void longLivedQueueAndRedactionAndLargeTopK() {
        var queue = new StructuresLab.BoundedQueue<String>(2);
        queue.enqueue("T-0"); queue.enqueue("T-1");
        for (int i=0; i<10000; i++) {
            check(queue.dequeue().equals("T-"+i), "long lived FIFO order");
            check(queue.enqueue("T-"+(i+2)) && queue.size()==2, "consumed slot reused");
        }
        var nodes=List.of("ingest","retrieve","policy","draft","review","redact");
        var edges=new java.util.ArrayList<>(List.of(new StructuresLab.Dependency("ingest","retrieve"),
                new StructuresLab.Dependency("retrieve","draft"),new StructuresLab.Dependency("policy","draft"),
                new StructuresLab.Dependency("draft","review"),new StructuresLab.Dependency("retrieve","redact"),
                new StructuresLab.Dependency("redact","draft")));
        check(StructuresLab.topologicalOrder(nodes,edges).equals(List.of("ingest","policy","retrieve","redact","draft","review")), "redact precedes draft");
        edges.add(new StructuresLab.Dependency("draft","retrieve"));
        boolean rejected=false;
        try { StructuresLab.topologicalOrder(nodes,edges); }
        catch (IllegalArgumentException expected) { rejected=expected.getMessage().contains("contains a cycle"); }
        check(rejected,"redaction cycle rejected");
        var items=new java.util.ArrayList<StructuresLab.Candidate>();
        for(int i=0;i<10000;i++) items.add(new StructuresLab.Candidate("P-%05d".formatted(i),(i*37)%101-50));
        var ordered=StructuresLab.sortedCandidates(items);
        for(int k:List.of(0,1,5,10001)) check(StructuresLab.topK(items,k).equals(ordered.subList(0,Math.min(k,items.size()))),"large TopK matches sort");
        check(StructuresLab.topK(items,5).stream().map(StructuresLab.Candidate::id).toList().equals(List.of("P-00030","P-00131","P-00232","P-00333","P-00434")),"large Top5 IDs match hand calculation");
        boolean duplicateRejected=false;
        try { StructuresLab.topK(List.of(new StructuresLab.Candidate("P-A",1),new StructuresLab.Candidate("P-A",2)),0); }
        catch(IllegalArgumentException expected) { duplicateRejected=true; }
        check(duplicateRejected,"K0 still rejects duplicate ID");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
