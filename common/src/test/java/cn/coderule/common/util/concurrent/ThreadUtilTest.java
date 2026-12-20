package cn.coderule.common.util.concurrent;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
