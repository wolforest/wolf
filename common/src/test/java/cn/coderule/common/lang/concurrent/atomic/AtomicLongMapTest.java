package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import cn.coderule.common.lang.exception.lang.IllegalAccessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AtomicLongMapTest {

    @Test
    public void test_addKeys_initializes_with_default_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1", "k2");

        assertEquals(0, map.get("k1"), "default constructor should use 0 as default value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_addKeys_uses_custom_default_value() {
        AtomicLongMap map = new AtomicLongMap(10);
        map.addKeys("k1");

        assertEquals(10, map.get("k1"), "keys should be initialized with the custom default value");
    }

    @Test
    public void test_addKeys_does_not_reset_existing_key() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");
        map.incrementAndGet("k1");

        map.addKeys("k1", "k2");

        assertEquals(1, map.get("k1"), "addKeys should keep the existing value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_set_updates_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        map.set("k1", 42);

        assertEquals(42, map.get("k1"));
    }

    @Test
    public void test_getAndIncrement_returns_previous_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertEquals(0, map.getAndIncrement("k1"));
        assertEquals(1, map.get("k1"));
        assertEquals(1, map.getAndIncrement("k1"));
        assertEquals(2, map.get("k1"));
    }

    @Test
    public void test_incrementAndGet_returns_new_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertEquals(1, map.incrementAndGet("k1"));
        assertEquals(2, map.incrementAndGet("k1"));
        assertEquals(2, map.get("k1"));
    }

    @Test
    public void test_getAndDecrement_returns_previous_value() {
        AtomicLongMap map = new AtomicLongMap(5);
        map.addKeys("k1");

        assertEquals(5, map.getAndDecrement("k1"));
        assertEquals(4, map.get("k1"));
    }

    @Test
    public void test_decrementAndGet_returns_new_value() {
        AtomicLongMap map = new AtomicLongMap(5);
        map.addKeys("k1");

        assertEquals(4, map.decrementAndGet("k1"));
        assertEquals(4, map.get("k1"));
    }

    @Test
    public void test_getAndAdd_returns_previous_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertEquals(0, map.getAndAdd("k1", 3));
        assertEquals(3, map.get("k1"));
        assertEquals(3, map.getAndAdd("k1", 2));
        assertEquals(5, map.get("k1"));
    }

    @Test
    public void test_addAndGet_returns_new_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertEquals(3, map.addAndGet("k1", 3));
        assertEquals(5, map.addAndGet("k1", 2));
        assertEquals(5, map.get("k1"));
    }

    @Test
    public void test_getAndSet_returns_previous_value() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertEquals(0, map.getAndSet("k1", 7));
        assertEquals(7, map.get("k1"));
    }

    @Test
    public void test_compareAndSet_succeeds_when_value_matches() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");

        assertTrue(map.compareAndSet("k1", 0, 9));
        assertEquals(9, map.get("k1"));
    }

    @Test
    public void test_compareAndSet_fails_when_value_mismatches() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1");
        map.set("k1", 1);

        assertFalse(map.compareAndSet("k1", 0, 9));
        assertEquals(1, map.get("k1"), "value should be unchanged after failed compareAndSet");
    }

    @Test
    public void test_missing_key_throws_IllegalAccessException() {
        AtomicLongMap map = new AtomicLongMap();

        assertThrows(IllegalAccessException.class, () -> map.get("missing"));
        assertThrows(IllegalAccessException.class, () -> map.set("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.getAndIncrement("missing"));
        assertThrows(IllegalAccessException.class, () -> map.incrementAndGet("missing"));
        assertThrows(IllegalAccessException.class, () -> map.getAndDecrement("missing"));
        assertThrows(IllegalAccessException.class, () -> map.decrementAndGet("missing"));
        assertThrows(IllegalAccessException.class, () -> map.getAndAdd("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.addAndGet("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.getAndSet("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.compareAndSet("missing", 0, 1));
    }

    @Test
    public void test_removeKeys_removes_key() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1", "k2");

        map.removeKeys("k1");

        assertThrows(IllegalAccessException.class, () -> map.get("k1"));
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_concurrent_increments_are_thread_safe() throws Exception {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("counter");

        int threads = 8;
        int incrementsPerThread = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < incrementsPerThread; j++) {
                        map.incrementAndGet("counter");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS), "all threads should finish in time");
        executor.shutdownNow();

        assertEquals(threads * incrementsPerThread, map.get("counter"),
                "incrementAndGet should not lose updates under concurrency");
    }

    @Test
    public void test_independent_keys_are_isolated() {
        AtomicLongMap map = new AtomicLongMap();
        map.addKeys("k1", "k2");

        map.incrementAndGet("k1");
        map.incrementAndGet("k1");

        assertEquals(2, map.get("k1"));
        assertEquals(0, map.get("k2"), "operations on one key should not affect another");
    }
}
