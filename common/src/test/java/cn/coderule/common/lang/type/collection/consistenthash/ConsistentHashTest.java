package cn.coderule.common.lang.type.collection.consistenthash;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConsistentHashTest {

    private static List<String> keys(int count) {
        List<String> keys = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            keys.add("key-" + i);
        }
        return keys;
    }

    private static ConsistentHash<String> ringOf(String... identities) {
        ConsistentHash<String> ring = ConsistentHash.of();
        for (String identity : identities) {
            ring.add(identity, identity);
        }
        return ring;
    }

    private static Map<String, String> routeAll(ConsistentHash<String> ring, List<String> keys) {
        Map<String, String> routes = new HashMap<>();
        for (String key : keys) {
            routes.put(key, ring.select(key));
        }
        return routes;
    }

    @Test
    public void selectReturnsNullOnEmptyRing() {
        assertNull(ConsistentHash.of().select("key-0"));
    }

    @Test
    public void singleNodeRoutesAllKeys() {
        ConsistentHash<String> ring = ringOf("n0");

        for (String key : keys(100)) {
            assertEquals("n0", ring.select(key));
        }
    }

    @Test
    public void routesOnlyToRegisteredNodesWithLooseBalance() {
        ConsistentHash<String> ring = ringOf("n0", "n1", "n2", "n3", "n4");
        Set<String> nodes = Set.of("n0", "n1", "n2", "n3", "n4");
        Map<String, Integer> hits = new HashMap<>();

        for (String key : keys(10000)) {
            String node = ring.select(key);
            assertTrue(nodes.contains(node), "routed to unknown node: " + node);
            hits.merge(node, 1, Integer::sum);
        }

        for (String node : nodes) {
            assertTrue(hits.getOrDefault(node, 0) >= 100, node + " received too few keys");
        }
    }

    @Test
    public void removeOnlyRemapsKeysOfTheRemovedNode() {
        ConsistentHash<String> ring = ringOf("n0", "n1", "n2", "n3");
        List<String> keys = keys(10000);
        Map<String, String> before = routeAll(ring, keys);

        ring.remove("n1");
        Set<String> remaining = Set.of("n0", "n2", "n3");
        Map<String, String> after = routeAll(ring, keys);

        for (String key : keys) {
            String oldNode = before.get(key);
            String newNode = after.get(key);
            if (!"n1".equals(oldNode)) {
                assertEquals(oldNode, newNode, "key must stay on its node: " + key);
            } else {
                assertTrue(remaining.contains(newNode), "remapped key must hit a remaining node: " + key);
            }
        }
        assertEquals(3, ring.size());
    }

    @Test
    public void addOnlyMovesKeysToTheNewNode() {
        ConsistentHash<String> ring = ringOf("n0", "n1", "n2");
        List<String> keys = keys(10000);
        Map<String, String> before = routeAll(ring, keys);

        ring.add("n3", "n3");
        Map<String, String> after = routeAll(ring, keys);

        boolean moved = false;
        for (String key : keys) {
            String oldNode = before.get(key);
            String newNode = after.get(key);
            assertTrue(oldNode.equals(newNode) || "n3".equals(newNode),
                "key may only stay or move to the new node: " + key);
            if (!oldNode.equals(newNode)) {
                moved = true;
            }
        }
        assertTrue(moved, "adding a node should attract some keys");
        assertEquals(4, ring.size());
    }

    @Test
    public void removeUnknownNodeIsNoOp() {
        ConsistentHash<String> ring = ringOf("n0", "n1");

        ring.remove("nX");
        assertEquals(2, ring.size());

        ring.remove("n0");
        assertEquals(1, ring.size());
        for (String key : keys(100)) {
            assertEquals("n1", ring.select(key));
        }
    }

    @Test
    public void duplicateIdentityRejected() {
        ConsistentHash<String> ring = ConsistentHash.of();
        ring.add("A", "n0");

        assertThrows(IllegalArgumentException.class, () -> ring.add("B", "n0"));
    }

    @Test
    public void sameNodeWithDifferentIdentityRejected() {
        ConsistentHash<String> ring = ConsistentHash.of();
        ring.add("A", "n0");

        assertThrows(IllegalArgumentException.class, () -> ring.add("A", "n1"));
    }

    @Test
    public void reAddingSameNodeIsIdempotent() {
        ConsistentHash<String> ring = ConsistentHash.of();
        ring.add("A", "n0");
        ring.add("A", "n0");

        assertEquals(1, ring.size());
        for (String key : keys(100)) {
            assertEquals("A", ring.select(key));
        }
    }

    @Test
    public void nonPositiveVirtualNodesRejected() {
        assertThrows(IllegalArgumentException.class, () -> ConsistentHash.of(0));
        assertThrows(IllegalArgumentException.class, () -> ConsistentHash.of(-1));
    }

    @Test
    public void customHashFunctionDrivesSelection() {
        ToLongFunction<String> hash = String::hashCode;
        ConsistentHash<String> ring = ConsistentHash.of(1, hash);
        ring.add("A", "a");
        ring.add("B", "b");
        ring.add("C", "c");

        // replicate the ring independently, the vnode string is identity + "#" + 0
        Map<String, Long> points = Map.of(
            "A", hash.applyAsLong("a#0"),
            "B", hash.applyAsLong("b#0"),
            "C", hash.applyAsLong("c#0")
        );

        for (String key : keys(200)) {
            long keyHash = hash.applyAsLong(key);
            String ceiling = null;
            long ceilingHash = Long.MAX_VALUE;
            String lowest = null;
            long lowestHash = Long.MAX_VALUE;
            for (Map.Entry<String, Long> point : points.entrySet()) {
                long h = point.getValue();
                if (h >= keyHash && h < ceilingHash) {
                    ceilingHash = h;
                    ceiling = point.getKey();
                }
                if (h < lowestHash) {
                    lowestHash = h;
                    lowest = point.getKey();
                }
            }

            assertEquals(ceiling != null ? ceiling : lowest, ring.select(key), "unexpected routing for: " + key);
        }
    }

    @Test
    public void sizeReflectsRegisteredNodes() {
        ConsistentHash<String> ring = ConsistentHash.of();
        assertEquals(0, ring.size());

        ring.add("A", "n0");
        ring.add("B", "n1");
        assertEquals(2, ring.size());

        ring.remove("A");
        assertEquals(1, ring.size());
    }
}
