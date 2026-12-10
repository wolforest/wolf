package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.function.LongBinaryOperator;

/**
 * A map of accumulators backed by {@link LongAccumulator}, stored in a {@link ConcurrentMap}.
 *
 * <p>Each key applies the same reduction function on every {@link #accumulate(K, long)}, so the
 * map is not limited to sums: typical functions are {@code Math::max} and {@code Math::min}. The
 * function must be side-effect-free (it may be re-applied when updates race), and since the
 * order of updates is not guaranteed it should be associative and commutative.
 *
 * <p>Thread-safe for arbitrary concurrent use: structural changes ({@link #addKeys(K...)},
 * {@link #removeKeys(K...)}) may run concurrently with accumulating operations. Missing keys
 * are created lazily with {@code defaultValue} (0 by default) as the accumulator identity on
 * the first mutating operation, so no registration step is required. {@link #get(K)} does not
 * create entries and reads missing keys as {@code defaultValue}. For max/min functions pick
 * {@code Long.MIN_VALUE} / {@code Long.MAX_VALUE} as {@code defaultValue}.
 *
 * <p>One caveat: an accumulator handed out to a mutating operation may have been removed by
 * {@link #removeKeys(K...)} in the meantime, in which case the update lands on an orphaned
 * accumulator and is lost, or a fresh accumulator is created afterward. Avoid removing a key
 * while other threads are still updating it, or accept the approximate semantics.
 *
 * <p>Like {@link LongAdderMap}, {@link #get(K)} may not reflect the exact value while other
 * threads are updating the same key. Use {@link AtomicLongMap} when strong read consistency or
 * {@code compareAndSet} is required.
 */
public class LongAccumulatorMap<K> {
    private final LongBinaryOperator accumulatorFunction;
    private final long defaultValue;
    private final ConcurrentMap<K, LongAccumulator> map;

    public LongAccumulatorMap(LongBinaryOperator accumulatorFunction) {
        this(accumulatorFunction, 0);
    }

    public LongAccumulatorMap(LongBinaryOperator accumulatorFunction, long defaultValue) {
        this.map = new ConcurrentHashMap<>();
        this.accumulatorFunction = accumulatorFunction;
        this.defaultValue = defaultValue;
    }

    @SafeVarargs
    public final void addKeys(K... keys) {
        for (K key : keys) {
            map.computeIfAbsent(
                key,
                _ -> createAccumulator()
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
        LongAccumulator accumulator = map.get(key);
        return null == accumulator ? defaultValue : accumulator.get();
    }

    /**
     * There is deliberately no {@code set(K, long)}: a forced value is not expressible for an
     * arbitrary reduction function. Use {@link #reset(K)} followed by {@link #accumulate(K, long)}
     * when the function admits it (e.g. max with an identity lower than every possible value).
     */
    public void accumulate(K key, long x) {
        getOrCreate(key).accumulate(x);
    }

    public void reset(K key) {
        getOrCreate(key).reset();
    }

    public long getThenReset(K key) {
        return getOrCreate(key).getThenReset();
    }

    private LongAccumulator createAccumulator() {
        return new LongAccumulator(accumulatorFunction, defaultValue);
    }

    private LongAccumulator getOrCreate(K key) {
        return map.computeIfAbsent(
            key,
            _ -> createAccumulator()
        );
    }
}
