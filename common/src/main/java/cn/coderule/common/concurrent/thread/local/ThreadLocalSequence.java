
package cn.coderule.common.concurrent.thread.local;

import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

public class ThreadLocalSequence {
    private final static int POSITIVE_MASK = 0x7FFFFFFF;

    private final ThreadLocal<Integer> index;
    private final Random random;

    public ThreadLocalSequence() {
        this.random = new Random();
        this.index = ThreadLocal.withInitial(() -> {
            int index = this.random.nextInt();
           return index & POSITIVE_MASK;
        });
    }

    public int incrementAndGet() {
        Integer current = this.index.get();
        int index = current == null ? random.nextInt() : current;

        index &= POSITIVE_MASK;
        // wraps at Integer.MAX_VALUE back to 0, staying non-negative
        index = (index == Integer.MAX_VALUE) ? 0 : index + 1;
        this.index.set(index);
        return index;
    }

    public void reset() {
        int index = Math.abs(random.nextInt(Integer.MAX_VALUE));
        this.index.set(index);
    }

    @Override
    public String toString() {
        return "ThreadLocalIndex{" +
            "threadLocalIndex=" + index.get() +
            '}';
    }
}
