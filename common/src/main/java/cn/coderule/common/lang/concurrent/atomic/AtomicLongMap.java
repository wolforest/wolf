package cn.coderule.common.lang.concurrent.atomic;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import cn.coderule.common.lang.exception.lang.IllegalAccessException;

public class AtomicLongMap {
    private final long defaultValue;
    private final Map<String, AtomicLong> map;

    public AtomicLongMap() {
        this(0);
    }

    public AtomicLongMap(long defaultValue) {
        this.map = new HashMap<>();
        this.defaultValue = defaultValue;
    }

    public synchronized void addKeys(String... keys) {
        for (String key : keys) {
            map.computeIfAbsent(
                key,
                _ -> new AtomicLong(defaultValue)
            );
        }
    }

    public synchronized void removeKeys(String... keys) {
        for (String key : keys) {
            map.remove(key);
        }
    }

    public long get(String key) {
        return getLong(key).get();
    }

    public void set(String key, long newValue) {
        getLong(key).set(newValue);
    }

    public long getAndIncrement(String key) {
        return getLong(key).getAndIncrement();
    }

    public long incrementAndGet(String key) {
        return getLong(key).incrementAndGet();
    }

    public long getAndDecrement(String key) {
        return getLong(key).getAndDecrement();
    }

    public long decrementAndGet(String key) {
        return getLong(key).decrementAndGet();
    }

    public long getAndAdd(String key, long delta) {
        return getLong(key).getAndAdd(delta);
    }

    public long addAndGet(String key, long delta) {
        return getLong(key).addAndGet(delta);
    }

    public long getAndSet(String key, long newValue) {
        return getLong(key).getAndSet(newValue);
    }

    public boolean compareAndSet(String key, long expect, long update) {
        return getLong(key).compareAndSet(expect, update);
    }

    private AtomicLong getLong(String key) {
        AtomicLong atomicLong = map.get(key);
        if (atomicLong == null) {
            throw new IllegalAccessException("[AtomicMap]Key not Found" + key);
        }
        return atomicLong;
    }


}
