package cn.coderule.common.concurrent.thread.local;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("unchecked")
public class ThreadLocalSequenceTest {

    @Test
    public void incrementAndGetIsMonotonicPerThread() {
        ThreadLocalSequence sequence = new ThreadLocalSequence();
        int first = sequence.incrementAndGet();
        int second = sequence.incrementAndGet();
        assertTrue(second == first + 1 || (first == Integer.MAX_VALUE && second == 0),
            "monotonic, wrapping at Integer.MAX_VALUE");
    }

    @Test
    public void incrementAndGetWrapsBackToZero() throws Exception {
        ThreadLocalSequence sequence = new ThreadLocalSequence();

        Field field = ThreadLocalSequence.class.getDeclaredField("index");
        field.setAccessible(true);
        ThreadLocal<Integer> index = (ThreadLocal<Integer>) field.get(sequence);
        index.set(Integer.MAX_VALUE);

        assertEquals(0, sequence.incrementAndGet(), "wraps to 0 instead of Integer.MIN_VALUE");
        assertEquals(1, sequence.incrementAndGet());
    }
}
