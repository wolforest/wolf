package cn.coderule.common.util.concurrent;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ThreadUtilTest {

    @Test
    public void threadUtilsWrappers() throws Exception {
        Thread current = Thread.currentThread();

        Collection<Thread> all = ThreadUtil.getAllThreads();
        assertNotNull(all);
        assertTrue(all.contains(current));

        Collection<Thread> found = ThreadUtil.findThreadsByName(current.getName());
        assertTrue(found.contains(current));

        assertEquals(current, ThreadUtil.findThreadById(current.getId()));

        // neither should throw for short durations
        ThreadUtil.sleep(Duration.ofMillis(5));
        Thread joinable = ThreadUtil.create("thread-util-test-join", () -> { }, true);
        joinable.start();
        ThreadUtil.join(joinable, Duration.ofSeconds(1));
    }

    @Test
    public void sleepRestoresTheInterruptFlag() {
        Thread.currentThread().interrupt();
        AtomicBoolean interrupted = new AtomicBoolean(false);

        assertFalse(ThreadUtil.sleep(60_000), "a pre-set interrupt returns immediately as false");
        interrupted.set(Thread.interrupted());

        assertTrue(interrupted.get(), "the flag is restored for the next code to see");
    }

    @Test
    public void sleepKeepsWorkingWhenNotInterrupted() {
        long start = System.nanoTime();
        assertTrue(ThreadUtil.sleep(20));
        assertTrue((System.nanoTime() - start) >= 20_000_000L, "at least the requested time passed");
    }

    @Test
    public void safeSleepReportsTheInterruptAndRestoresTheFlag() {
        Thread.currentThread().interrupt();
        AtomicBoolean interrupted = new AtomicBoolean(false);

        assertFalse(ThreadUtil.safeSleep(60_000));
        interrupted.set(Thread.interrupted());

        assertTrue(interrupted.get());
    }

    @Test
    public void safeSleepGuaranteesTheMinimumDuration() {
        long start = System.nanoTime();
        assertTrue(ThreadUtil.safeSleep(100));
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMillis >= 95, "elapsed " + elapsedMillis + "ms is at least the requested 100ms");
    }
}
