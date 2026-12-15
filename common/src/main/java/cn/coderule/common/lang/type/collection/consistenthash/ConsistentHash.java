package cn.coderule.common.lang.type.collection.consistenthash;

import java.util.function.ToLongFunction;

/**
 * Consistent hashing ring, it routes keys to nodes with minimal remapping
 * when nodes join or leave
 *
 * <p>Contracts:
 * <ul>
 *     <li>add: identity is unique, binding an identity to a different node throws {@link IllegalArgumentException}, re-adding the same node is idempotent</li>
 *     <li>remove: it is a no-op if the node is not registered</li>
 *     <li>select: it returns null on an empty ring</li>
 * </ul>
 *
 * <p>It is not thread-safe, please synchronize externally
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public interface ConsistentHash<T> {
    int DEFAULT_VIRTUAL_NODES = 150;

    static <T> ConsistentHash<T> of() {
        return of(DEFAULT_VIRTUAL_NODES);
    }

    static <T> ConsistentHash<T> of(int virtualNodes) {
        return new DefaultConsistentHash<>(virtualNodes);
    }

    static <T> ConsistentHash<T> of(int virtualNodes, ToLongFunction<String> hashFunction) {
        return new DefaultConsistentHash<>(virtualNodes, hashFunction);
    }

    /**
     * Bind a node to the ring with a unique identity,
     * the identity is spread over the ring through virtual nodes
     */
    void add(T node, String identity);

    /**
     * Remove a node and all of its virtual nodes,
     * it is a no-op if the node is not registered
     */
    void remove(T node);

    /**
     * Route the key to the first node clockwise on the ring,
     * it returns null on an empty ring
     */
    T select(String key);

    /**
     * Number of registered nodes
     */
    int size();
}
