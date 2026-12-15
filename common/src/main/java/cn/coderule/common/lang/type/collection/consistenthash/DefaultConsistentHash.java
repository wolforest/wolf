package cn.coderule.common.lang.type.collection.consistenthash;

import com.google.common.hash.Hashing;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.ToLongFunction;

/**
 * A self-contained consistent-hash ring backed by a TreeMap,
 * virtual nodes spread each node over the ring for a balanced distribution
 *
 * <p>It is not thread-safe, please synchronize externally
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public class DefaultConsistentHash<T> implements ConsistentHash<T> {
    private final int virtualNodes;
    private final ToLongFunction<String> hashFunction;
    private final NavigableMap<Long, T> ring = new TreeMap<>();
    private final Map<T, List<Long>> nodeHashes = new HashMap<>();
    private final Map<String, T> identityIndex = new HashMap<>();

    public DefaultConsistentHash() {
        this(ConsistentHash.DEFAULT_VIRTUAL_NODES);
    }

    public DefaultConsistentHash(int virtualNodes) {
        this(virtualNodes, DefaultConsistentHash::murmur3);
    }

    public DefaultConsistentHash(int virtualNodes, ToLongFunction<String> hashFunction) {
        if (virtualNodes <= 0) {
            throw new IllegalArgumentException("virtualNodes must be positive: " + virtualNodes);
        }
        this.virtualNodes = virtualNodes;
        this.hashFunction = Objects.requireNonNull(hashFunction, "hashFunction is null");
    }

    @Override
    public void add(T node, String identity) {
        Objects.requireNonNull(node, "node is null");
        Objects.requireNonNull(identity, "identity is null");

        T bound = identityIndex.get(identity);
        if (bound != null) {
            if (bound.equals(node)) {
                return;
            }
            throw new IllegalArgumentException("identity is already bound to another node: " + identity);
        }
        if (nodeHashes.containsKey(node)) {
            throw new IllegalArgumentException("node is already registered with another identity: " + node);
        }

        List<Long> hashes = new ArrayList<>(virtualNodes);
        for (int i = 0; i < virtualNodes; i++) {
            long hash = hashFunction.applyAsLong(identity + "#" + i);
            hashes.add(hash);
            ring.put(hash, node);
        }
        nodeHashes.put(node, hashes);
        identityIndex.put(identity, node);
    }

    @Override
    public void remove(T node) {
        List<Long> hashes = nodeHashes.remove(node);
        if (hashes == null) {
            return;
        }

        for (Long hash : hashes) {
            ring.remove(hash);
        }
        identityIndex.values().remove(node);
    }

    @Override
    public T select(String key) {
        if (ring.isEmpty()) {
            return null;
        }
        Objects.requireNonNull(key, "key is null");

        long hash = hashFunction.applyAsLong(key);
        Map.Entry<Long, T> entry = ring.ceilingEntry(hash);
        if (entry == null) {
            entry = ring.firstEntry();
        }
        return entry.getValue();
    }

    @Override
    public int size() {
        return nodeHashes.size();
    }

    private static long murmur3(String input) {
        return Hashing.murmur3_128().hashString(input, StandardCharsets.UTF_8).asLong();
    }
}
