package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AtomicLongMapTest {

    @Test
    public void test_addKeys_initializes_with_default_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1", "k2");

        assertEquals(0, map.get("k1"), "default constructor should use 0 as default value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_addKeys_uses_custom_default_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>(10);
        map.addKeys("k1");

        assertEquals(10, map.get("k1"), "keys should be initialized with the custom default value");
    }

    @Test
    public void test_addKeys_does_not_reset_existing_key() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");
        map.incrementAndGet("k1");

        map.addKeys("k1", "k2");

        assertEquals(1, map.get("k1"), "addKeys should keep the existing value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_set_updates_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        map.set("k1", 42);

        assertEquals(42, map.get("k1"));
    }

    @Test
    public void test_getAndIncrement_returns_previous_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertEquals(0, map.getAndIncrement("k1"));
        assertEquals(1, map.get("k1"));
        assertEquals(1, map.getAndIncrement("k1"));
        assertEquals(2, map.get("k1"));
    }

    @Test
    public void test_incrementAndGet_returns_new_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertEquals(1, map.incrementAndGet("k1"));
        assertEquals(2, map.incrementAndGet("k1"));
        assertEquals(2, map.get("k1"));
    }

    @Test
    public void test_getAndDecrement_returns_previous_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>(5);
        map.addKeys("k1");

        assertEquals(5, map.getAndDecrement("k1"));
        assertEquals(4, map.get("k1"));
    }

    @Test
    public void test_decrementAndGet_returns_new_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>(5);
        map.addKeys("k1");

        assertEquals(4, map.decrementAndGet("k1"));
        assertEquals(4, map.get("k1"));
    }

    @Test
    public void test_getAndAdd_returns_previous_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertEquals(0, map.getAndAdd("k1", 3));
        assertEquals(3, map.get("k1"));
        assertEquals(3, map.getAndAdd("k1", 2));
        assertEquals(5, map.get("k1"));
    }

    @Test
    public void test_addAndGet_returns_new_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertEquals(3, map.addAndGet("k1", 3));
        assertEquals(5, map.addAndGet("k1", 2));
        assertEquals(5, map.get("k1"));
    }

    @Test
    public void test_getAndSet_returns_previous_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertEquals(0, map.getAndSet("k1", 7));
        assertEquals(7, map.get("k1"));
    }

    @Test
    public void test_compareAndSet_succeeds_when_value_matches() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");

        assertTrue(map.compareAndSet("k1", 0, 9));
        assertEquals(9, map.get("k1"));
    }

    @Test
    public void test_compareAndSet_fails_when_value_mismatches() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1");
        map.set("k1", 1);

        assertFalse(map.compareAndSet("k1", 0, 9));
        assertEquals(1, map.get("k1"), "value should be unchanged after failed compareAndSet");
    }

    @Test
    public void test_missing_key_is_read_as_default_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>();

        assertEquals(0, map.get("missing"), "missing keys should read as 0 without being created");
    }

    @Test
    public void test_missing_key_auto_creates_on_mutation() {
        AtomicLongMap<String> map = new AtomicLongMap<>();

        assertEquals(1, map.incrementAndGet("k1"));
        assertEquals(0, map.getAndIncrement("k2"));
        assertEquals(1, map.get("k2"));
        assertEquals(3, map.addAndGet("k3", 3));
        assertEquals(-1, map.decrementAndGet("k4"));
        assertEquals(0, map.getAndSet("k5", 7));
        assertEquals(7, map.get("k5"));
        assertTrue(map.compareAndSet("k6", 0, 9), "missing key should be treated as 0 for compareAndSet");
        assertEquals(9, map.get("k6"));

        map.set("k7", 42);
        assertEquals(42, map.get("k7"));
    }

    @Test
    public void test_missing_key_uses_custom_default_value() {
        AtomicLongMap<String> map = new AtomicLongMap<>(10);

        assertEquals(10, map.get("missing"), "missing keys should read as the custom default value");
        assertEquals(11, map.incrementAndGet("missing"));
    }

    @Test
    public void test_removeKeys_removes_key() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1", "k2");
        map.incrementAndGet("k1");

        map.removeKeys("k1");

        assertEquals(0, map.get("k1"), "removed keys should read as the default value again");
        assertEquals(1, map.incrementAndGet("k1"), "a removed key should start a fresh counter");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_concurrent_increments_are_thread_safe() throws Exception {
        AtomicLongMap<String> map = new AtomicLongMap<>();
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
    public void test_structural_changes_are_safe_during_counting() throws Exception {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("counter");

        int increments = 10000;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch doneLatch = new CountDownLatch(2);

        executor.submit(() -> {
            try {
                for (int i = 0; i < increments; i++) {
                    map.incrementAndGet("counter");
                }
            } finally {
                doneLatch.countDown();
            }
        });
        executor.submit(() -> {
            try {
                for (int i = 0; i < 1000; i++) {
                    map.addKeys("noise1", "noise2");
                    map.removeKeys("noise1");
                }
            } finally {
                doneLatch.countDown();
            }
        });

        assertTrue(doneLatch.await(10, TimeUnit.SECONDS), "all threads should finish in time");
        executor.shutdownNow();

        assertEquals(increments, map.get("counter"),
                "structural changes on other keys should not affect the counted key");
    }

    @Test
    public void test_independent_keys_are_isolated() {
        AtomicLongMap<String> map = new AtomicLongMap<>();
        map.addKeys("k1", "k2");

        map.incrementAndGet("k1");
        map.incrementAndGet("k1");

        assertEquals(2, map.get("k1"));
        assertEquals(0, map.get("k2"), "operations on one key should not affect another");
    }
}
