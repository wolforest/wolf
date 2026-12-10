package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * A map of counters backed by {@link LongAdder}, stored in a {@link ConcurrentMap}.
 *
 * <p>Thread-safe for arbitrary concurrent use: structural changes ({@link #addKeys(K...)},
 * {@link #removeKeys(K...)}) may run concurrently with counting operations. Missing keys
 * are created lazily with {@code defaultValue} (0 by default) on the first mutating operation,
 * so no registration step is required. {@link #get(K)} does not create entries and reads
 * missing keys as {@code defaultValue}.
 *
 * <p>One caveat: a counter handed out to a mutating operation may have been removed by
 * {@link #removeKeys(K...)} in the meantime, in which case the update lands on an
 * orphaned counter and is lost, or a fresh counter is created afterward. Avoid removing a
 * key while other threads are still updating it, or accept the approximate semantics.
 *
 * <p>{@link LongAdder} trades atomic snapshot reads for higher write throughput under
 * contention, so {@link #get(K)} may not reflect the exact value while other threads
 * are updating the same key. Use {@link AtomicLongMap} when strong read consistency or
 * {@code compareAndSet} is required. Use {@link LongAccumulatorMap} for custom reduction
 * functions such as max or min.
 */
public class LongAdderMap<K> {
    private final long defaultValue;
    private final ConcurrentMap<K, LongAdder> map;

    public LongAdderMap() {
        this(0);
    }

    public LongAdderMap(long defaultValue) {
        this.map = new ConcurrentHashMap<>();
        this.defaultValue = defaultValue;
    }

    @SafeVarargs
    public final void addKeys(K... keys) {
        for (K key : keys) {
            map.computeIfAbsent(
                key,
                _ -> createAdder()
            );
        }
    }

    @SafeVarargs
    public final void removeKeys(K... keys) {
        for (K key : keys) {
            map.remove(key);
        }
    }

    public long get(K key) {
        LongAdder adder = map.get(key);
        return null == adder ? defaultValue : adder.sum();
    }

    public void set(K key, long newValue) {
        LongAdder adder = getOrCreate(key);
        adder.reset();
        adder.add(newValue);
    }

    public void increment(K key) {
        getOrCreate(key).increment();
    }

    public void decrement(K key) {
        getOrCreate(key).decrement();
    }

    public void add(K key, long delta) {
        getOrCreate(key).add(delta);
    }

    public long sumThenReset(K key) {
        return getOrCreate(key).sumThenReset();
    }

    public void reset(K key) {
        getOrCreate(key).reset();
    }

    private LongAdder createAdder() {
        LongAdder adder = new LongAdder();
        adder.add(defaultValue);
        return adder;
    }

    private LongAdder getOrCreate(K key) {
        return map.computeIfAbsent(
            key,
            _ -> createAdder()
        );
    }
}
