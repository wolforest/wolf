package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import cn.coderule.common.lang.exception.lang.IllegalAccessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LongAdderMapTest {

    @Test
    public void test_addKeys_initializes_with_default_value() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1", "k2");

        assertEquals(0, map.get("k1"), "default constructor should use 0 as default value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_addKeys_uses_custom_default_value() {
        LongAdderMap map = new LongAdderMap(10);
        map.addKeys("k1");

        assertEquals(10, map.get("k1"), "keys should be initialized with the custom default value");
    }

    @Test
    public void test_addKeys_does_not_reset_existing_key() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1");
        map.increment("k1");

        map.addKeys("k1", "k2");

        assertEquals(1, map.get("k1"), "addKeys should keep the existing value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_set_replaces_value() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1");
        map.add("k1", 5);

        map.set("k1", 42);

        assertEquals(42, map.get("k1"));
    }

    @Test
    public void test_increment_accumulates() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1");

        map.increment("k1");
        map.increment("k1");

        assertEquals(2, map.get("k1"));
    }

    @Test
    public void test_decrement_accumulates() {
        LongAdderMap map = new LongAdderMap(5);
        map.addKeys("k1");

        map.decrement("k1");

        assertEquals(4, map.get("k1"));
    }

    @Test
    public void test_add_supports_positive_and_negative_delta() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1");

        map.add("k1", 10);
        map.add("k1", -3);

        assertEquals(7, map.get("k1"));
    }

    @Test
    public void test_sumThenReset_returns_sum_and_clears_value() {
        LongAdderMap map = new LongAdderMap(2);
        map.addKeys("k1");
        map.add("k1", 3);

        assertEquals(5, map.sumThenReset("k1"), "sumThenReset should return the accumulated value");
        assertEquals(0, map.get("k1"), "sumThenReset should reset the counter");
    }

    @Test
    public void test_reset_clears_value() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1");
        map.add("k1", 7);

        map.reset("k1");

        assertEquals(0, map.get("k1"));
    }

    @Test
    public void test_missing_key_throws_IllegalAccessException() {
        LongAdderMap map = new LongAdderMap();

        assertThrows(IllegalAccessException.class, () -> map.get("missing"));
        assertThrows(IllegalAccessException.class, () -> map.set("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.increment("missing"));
        assertThrows(IllegalAccessException.class, () -> map.decrement("missing"));
        assertThrows(IllegalAccessException.class, () -> map.add("missing", 1));
        assertThrows(IllegalAccessException.class, () -> map.sumThenReset("missing"));
        assertThrows(IllegalAccessException.class, () -> map.reset("missing"));
    }

    @Test
    public void test_removeKeys_removes_key() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1", "k2");

        map.removeKeys("k1");

        assertThrows(IllegalAccessException.class, () -> map.get("k1"));
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_concurrent_increments_are_thread_safe() throws Exception {
        LongAdderMap map = new LongAdderMap();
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
                        map.increment("counter");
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
                "increment should not lose updates under concurrency");
    }

    @Test
    public void test_independent_keys_are_isolated() {
        LongAdderMap map = new LongAdderMap();
        map.addKeys("k1", "k2");

        map.increment("k1");
        map.increment("k1");

        assertEquals(2, map.get("k1"));
        assertEquals(0, map.get("k2"), "operations on one key should not affect another");
    }
}
