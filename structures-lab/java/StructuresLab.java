import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class StructuresLab {
    private StructuresLab() {}

    static final class BoundedQueue<T> {
        private final int capacity;
        private final ArrayDeque<T> items = new ArrayDeque<>();

        BoundedQueue(int capacity) {
            if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
            this.capacity = capacity;
        }

        boolean enqueue(T item) {
            if (items.size() >= capacity) return false;
            items.addLast(item);
            return true;
        }

        T dequeue() { return items.pollFirst(); }
        int size() { return items.size(); }
    }

    record Candidate(String id, int score) {}

    static final class TreeNode {
        final String id;
        final List<TreeNode> children = new ArrayList<>();
        TreeNode(String id) { this.id = id; }
    }

    static final class StablePriorityQueue {
        private static final Comparator<Candidate> ORDER = Comparator
                .comparingInt(Candidate::score).reversed()
                .thenComparing(Candidate::id);
        private final PriorityQueue<Candidate> items = new PriorityQueue<>(ORDER);
        private final Set<String> ids = new HashSet<>();

        void add(Candidate candidate) {
            if (candidate == null || candidate.id() == null || candidate.id().isBlank()) {
                throw new IllegalArgumentException("candidate ID must not be blank");
            }
            if (!ids.add(candidate.id())) {
                throw new IllegalArgumentException("duplicate candidate ID: " + candidate.id());
            }
            items.add(candidate);
        }

        Candidate pop() {
            Candidate candidate = items.poll();
            if (candidate != null) ids.remove(candidate.id());
            return candidate;
        }

        int size() { return items.size(); }
    }

    static java.util.List<Candidate> topK(java.util.List<Candidate> candidates, int limit) {
        if (limit < 0) throw new IllegalArgumentException("limit must not be negative");
        Set<String> seen = new HashSet<>();
        Comparator<Candidate> bestFirst = StablePriorityQueue.ORDER;
        PriorityQueue<Candidate> best = new PriorityQueue<>(bestFirst.reversed());
        for (Candidate candidate : candidates) {
            if (candidate == null || candidate.id() == null || candidate.id().isBlank()) {
                throw new IllegalArgumentException("candidate ID must not be blank");
            }
            if (!seen.add(candidate.id())) {
                throw new IllegalArgumentException("duplicate candidate ID: " + candidate.id());
            }
            if (limit == 0) continue;
            if (best.size() < limit) best.add(candidate);
            else if (bestFirst.compare(candidate, best.peek()) < 0) {
                best.remove();
                best.add(candidate);
            }
        }
        java.util.List<Candidate> result = new java.util.ArrayList<>(best);
        result.sort(bestFirst);
        return java.util.List.copyOf(result);
    }

    static boolean balancedDelimiters(List<String> tokens) {
        var closingFor = java.util.Map.of("(", ")", "[", "]", "{", "}");
        var openingFor = java.util.Map.of(")", "(", "]", "[", "}", "{");
        var stack = new ArrayDeque<String>();
        for (String token : tokens) {
            if (closingFor.containsKey(token)) stack.push(token);
            else if (openingFor.containsKey(token)) {
                if (stack.isEmpty() || !stack.pop().equals(openingFor.get(token))) return false;
            } else throw new IllegalArgumentException("unsupported delimiter: " + token);
        }
        return stack.isEmpty();
    }

    static List<String> preorderIds(TreeNode root) {
        var ordered = new ArrayList<String>();
        Set<TreeNode> active = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<TreeNode> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        visit(root, ordered, active, visited, new HashSet<>());
        return List.copyOf(ordered);
    }

    private static void visit(TreeNode node, List<String> ordered, Set<TreeNode> active,
                              Set<TreeNode> visited, Set<String> ids) {
        if (node == null || node.id == null || node.id.isBlank()) {
            throw new IllegalArgumentException("tree node requires a non-blank ID");
        }
        if (active.contains(node)) throw new IllegalArgumentException("cycle detected at node: " + node.id);
        if (visited.contains(node) || !ids.add(node.id)) {
            throw new IllegalArgumentException("node appears more than once: " + node.id);
        }
        active.add(node);
        visited.add(node);
        ordered.add(node.id);
        for (TreeNode child : node.children) visit(child, ordered, active, visited, ids);
        active.remove(node);
    }

    record Dependency(String prerequisite, String dependent) {}

    static List<String> topologicalOrder(List<String> nodes, List<Dependency> dependencies) {
        var adjacency = new java.util.LinkedHashMap<String, List<String>>();
        var indegree = new java.util.LinkedHashMap<String, Integer>();
        for (String node : nodes) {
            if (node == null || node.isBlank()) throw new IllegalArgumentException("node ID must not be blank");
            if (indegree.containsKey(node)) throw new IllegalArgumentException("duplicate node ID: " + node);
            adjacency.put(node, new ArrayList<>());
            indegree.put(node, 0);
        }
        Set<Dependency> seen = new HashSet<>();
        for (Dependency dependency : dependencies) {
            if (dependency == null || dependency.prerequisite() == null || dependency.dependent() == null) {
                throw new IllegalArgumentException("dependency must contain prerequisite and dependent IDs");
            }
            if (!indegree.containsKey(dependency.prerequisite()) || !indegree.containsKey(dependency.dependent())) {
                throw new IllegalArgumentException("edge references an unknown node");
            }
            if (!seen.add(dependency)) throw new IllegalArgumentException("duplicate dependency edge");
            adjacency.get(dependency.prerequisite()).add(dependency.dependent());
            indegree.put(dependency.dependent(), indegree.get(dependency.dependent()) + 1);
        }
        var ready = new ArrayDeque<String>();
        for (Map.Entry<String, Integer> entry : indegree.entrySet()) {
            if (entry.getValue() == 0) ready.addLast(entry.getKey());
        }
        var result = new ArrayList<String>();
        while (!ready.isEmpty()) {
            String node = ready.removeFirst();
            result.add(node);
            for (String dependent : adjacency.get(node)) {
                int remaining = indegree.get(dependent) - 1;
                indegree.put(dependent, remaining);
                if (remaining == 0) ready.addLast(dependent);
            }
        }
        if (result.size() != nodes.size()) throw new IllegalArgumentException("dependency graph contains a cycle");
        return List.copyOf(result);
    }

    static List<Candidate> sortedCandidates(List<Candidate> candidates) {
        var ids = new HashSet<String>();
        for (Candidate candidate : candidates) {
            if (candidate == null || candidate.id() == null || candidate.id().isBlank()) {
                throw new IllegalArgumentException("candidate requires a non-blank ID");
            }
            if (!ids.add(candidate.id())) throw new IllegalArgumentException("duplicate candidate ID: " + candidate.id());
        }
        return candidates.stream().sorted(StablePriorityQueue.ORDER).toList();
    }

    public static void main(String[] args) {
        BoundedQueue<String> waiting = new BoundedQueue<>(2);
        System.out.println("enqueue T-01: " + waiting.enqueue("T-01"));
        System.out.println("enqueue T-02: " + waiting.enqueue("T-02"));
        System.out.println("enqueue T-03: " + waiting.enqueue("T-03"));
        System.out.println("dequeue: " + waiting.dequeue());
        var candidates = java.util.List.of(new Candidate("P-C", 4), new Candidate("P-B", 7), new Candidate("P-A", 7));
        System.out.println("top-2: " + String.join(", ", topK(candidates, 2).stream().map(Candidate::id).toList()));
        System.out.println("sorted: " + String.join(", ", sortedCandidates(candidates).stream().map(Candidate::id).toList()));
        System.out.println("nested delimiters: " + balancedDelimiters(List.of("(", "[", "]", ")")));
        var tree = new TreeNode("root");
        var branch = new TreeNode("A");
        branch.children.add(new TreeNode("A-1"));
        tree.children.add(branch);
        tree.children.add(new TreeNode("B"));
        System.out.println("tree preorder: " + String.join(", ", preorderIds(tree)));
        var nodes = List.of("ingest", "retrieve", "policy", "draft", "review");
        var dependencies = List.of(new Dependency("ingest", "retrieve"), new Dependency("retrieve", "draft"),
                new Dependency("policy", "draft"), new Dependency("draft", "review"));
        System.out.println("workflow order: " + String.join(", ", topologicalOrder(nodes, dependencies)));
    }
}
