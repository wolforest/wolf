package cn.coderule.common.concurrent.queue;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConcurrentLinkedBlockingQueueTest {

    @Test
    public void pollWithZeroTimeoutStillTriesOnce() throws InterruptedException {
        // BlockingQueue semantics: a zero timeout polls once, non-blocking
        ConcurrentLinkedBlockingQueue<String> queue = new ConcurrentLinkedBlockingQueue<>(4);
        assertNull(queue.poll(0, TimeUnit.MILLISECONDS), "an empty queue returns null");

        queue.put("a");
        assertEquals("a", queue.poll(0, TimeUnit.MILLISECONDS), "a zero timeout still polls the queue");
        assertNull(queue.poll(0, TimeUnit.MILLISECONDS), "the element was consumed by the zero-timeout poll");
    }

    @Test
    public void offerTakeAndPollRoundTrip() throws InterruptedException {
        ConcurrentLinkedBlockingQueue<String> queue = new ConcurrentLinkedBlockingQueue<>(2);
        assertTrue(queue.offer("a"));
        assertTrue(queue.offer("b"));
        assertFalse(queue.offer("c"), "bounded by the spaces semaphore");
        assertEquals(2, queue.size());

        assertEquals("a", queue.take());
        assertEquals("b", queue.poll(1, TimeUnit.SECONDS));
    }
}
