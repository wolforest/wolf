package cn.coderule.common.lang.concurrent.atomic;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LongAccumulatorMapTest {

    @Test
    public void test_addKeys_initializes_with_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Long::sum);
        map.addKeys("k1", "k2");

        assertEquals(0, map.get("k1"), "identity constructor should use 0 as default value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_addKeys_uses_custom_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);
        map.addKeys("k1");

        assertEquals(Long.MIN_VALUE, map.get("k1"),
                "keys should be initialized with the custom default value");
    }

    @Test
    public void test_addKeys_does_not_reset_existing_key() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Long::sum);
        map.addKeys("k1");
        map.accumulate("k1", 1);

        map.addKeys("k1", "k2");

        assertEquals(1, map.get("k1"), "addKeys should keep the existing value");
        assertEquals(0, map.get("k2"));
    }

    @Test
    public void test_accumulate_applies_the_function() {
        LongAccumulatorMap<String> maxMap = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);
        maxMap.accumulate("k1", 5);
        maxMap.accumulate("k1", 3);
        assertEquals(5, maxMap.get("k1"), "max should keep the largest value");
        maxMap.accumulate("k1", 10);
        assertEquals(10, maxMap.get("k1"));

        LongAccumulatorMap<String> sumMap = new LongAccumulatorMap<>(Long::sum);
        sumMap.accumulate("k1", 3);
        sumMap.accumulate("k1", 4);
        assertEquals(7, sumMap.get("k1"), "sum should add the values up");
    }

    @Test
    public void test_reset_then_accumulate_replaces_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);
        map.accumulate("k1", 5);

        map.reset("k1");
        map.accumulate("k1", 42);

        assertEquals(42, map.get("k1"), "reset + accumulate should replace the value for max");
    }

    @Test
    public void test_getThenReset_returns_value_and_resets_to_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, 2);
        map.accumulate("k1", 8);

        assertEquals(8, map.getThenReset("k1"), "getThenReset should return the accumulated value");
        assertEquals(2, map.get("k1"), "getThenReset should reset to the identity (default value)");
    }

    @Test
    public void test_reset_restores_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Long::sum, 2);
        map.accumulate("k1", 7);

        map.reset("k1");

        assertEquals(2, map.get("k1"), "reset should restore the identity (default value)");
    }

    @Test
    public void test_missing_key_is_read_as_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Long::sum);

        assertEquals(0, map.get("missing"), "missing keys should read as 0 without being created");
    }

    @Test
    public void test_missing_key_auto_creates_on_mutation() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);

        map.accumulate("k1", 5);
        assertEquals(5, map.get("k1"));
        map.accumulate("k2", 42);
        assertEquals(42, map.get("k2"));
        assertEquals(Long.MIN_VALUE, map.getThenReset("k3"),
                "missing key should be treated as the identity for getThenReset");
        assertEquals(Long.MIN_VALUE, map.get("k3"));
    }

    @Test
    public void test_missing_key_uses_custom_default_value() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);

        assertEquals(Long.MIN_VALUE, map.get("missing"),
                "missing keys should read as the custom default value");
        map.accumulate("missing", 10);
        assertEquals(10, map.get("missing"));
    }

    @Test
    public void test_removeKeys_removes_key() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);
        map.addKeys("k1", "k2");
        map.accumulate("k1", 7);

        map.removeKeys("k1");

        assertEquals(Long.MIN_VALUE, map.get("k1"), "removed keys should read as the default value again");
        map.accumulate("k1", 3);
        assertEquals(3, map.get("k1"), "a removed key should start a fresh accumulator");
        assertEquals(Long.MIN_VALUE, map.get("k2"));
    }

    @Test
    public void test_concurrent_accumulations_are_thread_safe() throws Exception {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);

        int threads = 8;
        int accumulationsPerThread = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            final long value = i + 1;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < accumulationsPerThread; j++) {
                        map.accumulate("counter", value);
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

        assertEquals(threads, map.get("counter"),
                "max should end up with the largest accumulated value");
    }

    @Test
    public void test_structural_changes_are_safe_during_counting() throws Exception {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Math::max, Long.MIN_VALUE);
        map.addKeys("counter");

        int accumulations = 10000;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch doneLatch = new CountDownLatch(2);

        executor.submit(() -> {
            try {
                for (int i = 1; i <= accumulations; i++) {
                    map.accumulate("counter", i);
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

        assertEquals(accumulations, map.get("counter"),
                "structural changes on other keys should not affect the counted key");
    }

    @Test
    public void test_independent_keys_are_isolated() {
        LongAccumulatorMap<String> map = new LongAccumulatorMap<>(Long::sum);
        map.addKeys("k1", "k2");

        map.accumulate("k1", 1);
        map.accumulate("k1", 1);

        assertEquals(2, map.get("k1"));
        assertEquals(0, map.get("k2"), "operations on one key should not affect another");
    }
}
