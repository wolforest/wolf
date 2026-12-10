package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A map of counters backed by {@link AtomicLong}, stored in a {@link ConcurrentMap}.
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
 * <p>Use {@link LongAdderMap} instead when write throughput under contention matters more
 * than exact intermediate reads; this class provides strongly consistent reads and
 * {@code compareAndSet}. Use {@link LongAccumulatorMap} for custom reduction functions
 * such as max or min.
 */
public class AtomicLongMap<K> {
    private final long defaultValue;
    private final ConcurrentMap<K, AtomicLong> map;

    public AtomicLongMap() {
        this(0);
    }

    public AtomicLongMap(long defaultValue) {
        this.map = new ConcurrentHashMap<>();
        this.defaultValue = defaultValue;
    }

    @SafeVarargs
    public final void addKeys(K... keys) {
        for (K key : keys) {
            map.computeIfAbsent(
                key,
                _ -> new AtomicLong(defaultValue)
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
        AtomicLong atomicLong = map.get(key);
        return null == atomicLong ? defaultValue : atomicLong.get();
    }

    public void set(K key, long newValue) {
        getOrCreate(key).set(newValue);
    }

    public long getAndIncrement(K key) {
        return getOrCreate(key).getAndIncrement();
    }

    public long incrementAndGet(K key) {
        return getOrCreate(key).incrementAndGet();
    }

    public long getAndDecrement(K key) {
        return getOrCreate(key).getAndDecrement();
    }

    public long decrementAndGet(K key) {
        return getOrCreate(key).decrementAndGet();
    }

    public long getAndAdd(K key, long delta) {
        return getOrCreate(key).getAndAdd(delta);
    }

    public long addAndGet(K key, long delta) {
        return getOrCreate(key).addAndGet(delta);
    }

    public long getAndSet(K key, long newValue) {
        return getOrCreate(key).getAndSet(newValue);
    }

    public boolean compareAndSet(K key, long expect, long update) {
        return getOrCreate(key).compareAndSet(expect, update);
    }

    private AtomicLong getOrCreate(K key) {
        return map.computeIfAbsent(
            key,
            _ -> new AtomicLong(defaultValue)
        );
    }
}
