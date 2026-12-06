package cn.coderule.common.lang.io.buffer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class BuffersTest {

    @Test
    public void test_pool_creates_a_pool_of_every_type() {
        for (BufferType type : BufferType.values()) {
            try (BufferPool pool = Buffers.pool(type, 1, 8)) {
                Class<? extends BufferPool> expected = switch (type) {
                    case ARRAY -> HeapPool.class;
                    case BUFFER -> DirectPool.class;
                    case SEGMENT -> SegmentPool.class;
                    case BYTEBUF -> ByteBufPool.class;
                };
                assertInstanceOf(expected, pool, type + ": the factory should pick the pool of the type");

                Buffer buffer = pool.acquire();
                assertEquals(type, buffer.type(), type + ": the buffer should be of the type");
                assertEquals(8, buffer.capacity(), type + ": the cell size");

                buffer.put(bytes(0, 8));
                buffer.close();
            }
        }
    }

    @Test
    public void test_pool_zero_on_recycle_cleans_the_cell() {
        try (BufferPool pool = Buffers.pool(BufferType.SEGMENT, 1, 8, true, true)) {
            Buffer first = pool.acquire();
            first.put(bytes(0, 8));
            first.close();

            Buffer second = pool.acquire();
            assertArrayEquals(new byte[8], second.toArray(), "the pool built with zeroOnRecycle should clean the cell");
            second.close();
        }
    }

    @Test
    public void test_pool_refuses_a_null_type() {
        NullPointerException exception = assertThrows(
            NullPointerException.class,
            () -> Buffers.pool(null, 1, 8)
        );

        assertEquals("type", exception.getMessage(), "the null type should be named");
    }

    private static byte[] bytes(int from, int to) {
        byte[] bytes = new byte[to - from];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (from + i);
        }
        return bytes;
    }
}
