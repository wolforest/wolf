package cn.coderule.common.lang.concurrent.atomic;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import cn.coderule.common.lang.exception.lang.IllegalAccessException;

/**
 * A map of counters backed by {@link LongAdder}.
 *
 * <p>{@link LongAdder} trades atomic snapshot reads for higher write throughput under
 * contention, so {@link #get(String)} may not reflect the exact value while other threads
 * are updating the same key. Use {@link AtomicLongMap} when strong read consistency or
 * {@code compareAndSet} is required.
 */
public class LongAdderMap {
    private final long defaultValue;
    private final Map<String, LongAdder> map;

    public LongAdderMap() {
        this(0);
    }

    public LongAdderMap(long defaultValue) {
        this.map = new HashMap<>();
        this.defaultValue = defaultValue;
    }

    public synchronized void addKeys(String... keys) {
        for (String key : keys) {
            map.computeIfAbsent(
                key,
                _ -> createAdder()
            );
        }
    }

    public synchronized void removeKeys(String... keys) {
        for (String key : keys) {
            map.remove(key);
        }
    }

    public long get(String key) {
        return getAdder(key).sum();
    }

    public void set(String key, long newValue) {
        LongAdder adder = getAdder(key);
        adder.reset();
        adder.add(newValue);
    }

    public void increment(String key) {
        getAdder(key).increment();
    }

    public void decrement(String key) {
        getAdder(key).decrement();
    }

    public void add(String key, long delta) {
        getAdder(key).add(delta);
    }

    public long sumThenReset(String key) {
        return getAdder(key).sumThenReset();
    }

    public void reset(String key) {
        getAdder(key).reset();
    }

    private LongAdder createAdder() {
        LongAdder adder = new LongAdder();
        adder.add(defaultValue);
        return adder;
    }

    private LongAdder getAdder(String key) {
        LongAdder adder = map.get(key);
        if (adder == null) {
            throw new IllegalAccessException("[LongAdderMap]Key not Found" + key);
        }
        return adder;
    }


}
