package cn.coderule.common.io.buffer.pool;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.BufferType;
import cn.coderule.common.io.buffer.Buffers;
import cn.coderule.common.io.buffer.impl.ByteBufBuffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ByteBufPoolTest {

    private static byte[] bytes(int from, int to) {
        byte[] bytes = new byte[to - from];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (from + i);
        }
        return bytes;
    }

    @Test
    public void test_acquire_hands_out_a_clean_cursor_over_the_cell_size() {
        try (BufferPool pool = new ByteBufPool(100)) {
            Buffer buffer = pool.acquire();

            assertEquals(BufferType.BYTEBUF, buffer.type(), "the pool hands out byte buf buffers");
            assertEquals(pool.cellSize(), 100, "cellSize() should name the requested size");
            assertTrue(buffer.capacity() >= pool.cellSize(), "the capacity is rounded up to a size class");
            assertEquals(0, buffer.position(), "position should be clean");
            assertFalse(buffer.isReadOnly(), "isReadOnly");
            assertTrue(buffer.isDirect(), "pooled buffers are direct");

            buffer.close();
        }
    }

    @Test
    public void test_close_returns_the_memory_and_the_residue_stays() {
        ByteBufPool pool = new ByteBufPool(100);
        Buffer first = pool.acquire();

        ByteBuf cell = ((ByteBufBuffer) first).byteBuf();
        first.put(bytes(0, 8));
        first.close();

        assertEquals(0, cell.refCnt(), "the recycle should have released the memory back to the pool of Netty");

        Buffer second = pool.acquire();

        assertEquals(0, second.position(), "the cursor should be clean again");
        assertArrayEquals(bytes(0, 8), second.slice(0, 8).toArray(), "the memory keeps the residue of its previous use");
        assertNotSame(cell, ((ByteBufBuffer) second).byteBuf(), "netty recycles its wrapper objects too, the memory is what comes back");
        assertEquals(100, second.capacity(), "the capacity should be the same size class");

        second.close();
    }

    @Test
    public void test_views_die_when_the_pooled_buffer_is_returned() {
        try (ByteBufPool pool = new ByteBufPool(100)) {
            Buffer buffer = pool.acquire();
            Buffer slice = buffer.slice(2, 4);
            Buffer duplicate = buffer.duplicate();
            Buffer readOnly = buffer.asReadOnly();

            buffer.close();

            for (Buffer view : new Buffer[] {slice, duplicate, readOnly}) {
                assertThrows(IllegalStateException.class, view::get, view + " should be unusable after the return");
            }
        }
    }

    @Test
    public void test_there_is_no_exhaustion() {
        try (ByteBufPool pool = new ByteBufPool(100)) {
            Buffer one = pool.acquire();
            Buffer two = pool.acquire();
            Buffer three = pool.acquire();

            // unlike a pool that owns its cells, the wrapper of Netty grows without limit
            one.put(bytes(0, 8));
            two.put(bytes(0, 8));
            three.put(bytes(0, 8));

            assertArrayEquals(bytes(0, 8), one.flip().toArray(), "the first buffer");
            assertArrayEquals(bytes(0, 8), two.flip().toArray(), "the second buffer");
            assertArrayEquals(bytes(0, 8), three.flip().toArray(), "the third buffer");

            one.close();
            two.close();
            three.close();
        }
    }

    @Test
    public void test_recycle_only_takes_its_own_buffers_and_only_once() {
        ByteBufPool pool = new ByteBufPool(100);
        Buffer mine = pool.acquire();
        Buffer foreign = Buffers.allocate(8);
        ByteBufPool other = new ByteBufPool(100);
        Buffer theirs = other.acquire();

        assertThrows(
            IllegalArgumentException.class,
            () -> pool.recycle(foreign),
            "a foreign buffer is refused"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> pool.recycle(theirs),
            "a buffer of another pool is refused"
        );

        mine.close();

        IllegalArgumentException twice = assertThrows(
            IllegalArgumentException.class,
            () -> pool.recycle(mine)
        );

        assertTrue(twice.getMessage().contains("returned already"), "a buffer that came back already is refused twice");

        theirs.close();
        // closing a pool that borrows from Netty frees nothing: both pools keep working
        pool.close();
        Buffer afterClose = pool.acquire();
        afterClose.close();
        other.close();
    }

    @Test
    public void test_recycle_refuses_a_same_type_cell_the_pool_never_lent() {
        try (ByteBufPool pool = new ByteBufPool(8)) {
            // byte buffer storage, but never lent by a pool: the refusal must be the documented
            // IllegalArgumentException, not a netty release of storage the pool does not own
            Buffer foreign = Buffers.allocate(BufferType.BYTEBUF, 8);

            assertThrows(
                IllegalArgumentException.class,
                () -> pool.recycle(foreign),
                "a same-type foreign buffer is refused"
            );
            foreign.close();
        }
    }

    @Test
    public void test_recycle_then_close_is_a_no_op() {
        try (ByteBufPool pool = new ByteBufPool(8)) {
            Buffer buffer = pool.acquire();
            pool.recycle(buffer);

            assertDoesNotThrow(buffer::close, "closing an already returned buffer is a no-op");

            Buffer again = pool.acquire();
            assertTrue(again.capacity() >= pool.cellSize(), "the cell is lent out again");
            again.close();
        }
    }

    @Test
    public void test_a_bounded_pool_that_grows_hands_out_non_pooled_buffers_past_the_cap() {
        ByteBufPool pool = new ByteBufPool(100, 1, true);
        Buffer tracked = pool.acquire();
        ByteBuf trackedCell = ((ByteBufBuffer) tracked).byteBuf();

        // the cap is reached: the buffer grows over storage the pool does not track
        Buffer grown = pool.acquire();
        assertEquals(BufferType.BYTEBUF, grown.type(), "the grown buffer is a byte buf buffer too");
        assertEquals(100, grown.capacity(), "the grown buffer is unpooled, so the capacity is exact");
        assertNotSame(trackedCell, ((ByteBufBuffer) grown).byteBuf(), "the grown buffer has storage of its own");

        grown.close();

        assertEquals(0, ((ByteBufBuffer) grown).byteBuf().refCnt(), "the grown storage should be freed by its own close");
        IllegalArgumentException refused = assertThrows(
            IllegalArgumentException.class,
            () -> pool.recycle(grown)
        );
        assertTrue(refused.getMessage().contains("not lent by this pool"), "the pool does not track the grown buffer");

        tracked.close();

        assertEquals(0, trackedCell.refCnt(), "the tracked cell should go back to the pool of Netty");
        assertEquals(1, ((ByteBufBuffer) pool.acquire()).byteBuf().refCnt(), "the pool should keep working");
    }

    @Test
    public void test_a_bounded_pool_that_does_not_grow_fails_fast_past_the_cap() {
        ByteBufPool pool = new ByteBufPool(100, 1, false);
        Buffer tracked = pool.acquire();

        IllegalStateException exception = assertThrows(
            IllegalStateException.class,
            pool::acquire
        );

        assertEquals("pool exhausted: all 1 buffers are out", exception.getMessage(), "the refusal should say why");

        tracked.close();

        Buffer again = assertDoesNotThrow(pool::acquire, "a returned buffer should make room again");
        again.close();
    }

    @Test
    public void test_an_allocation_failure_does_not_lose_the_cap() {
        PooledByteBufAllocator failing = new PooledByteBufAllocator(true) {
            private int calls;

            @Override
            protected ByteBuf newDirectBuffer(int initialCapacity, int maxCapacity) {
                if (calls++ == 0) {
                    throw new OutOfMemoryError("allocation failed for the test");
                }
                return super.newDirectBuffer(initialCapacity, maxCapacity);
            }
        };
        ByteBufPool pool = new ByteBufPool(failing, 8, 1, false);

        assertThrows(OutOfMemoryError.class, pool::acquire, "the allocation failure should reach the caller");

        // the failed attempt must not take the only slot of the cap: the pool lends it again
        Buffer buffer = pool.acquire();
        assertTrue(buffer.capacity() >= 8, "the pool should lend the slot out after a failed allocation");
        buffer.close();
    }

    @Test
    public void test_zero_on_recycle_cleans_the_memory() {
        ByteBufPool pool = new ByteBufPool(100, 0, true, true);
        Buffer first = pool.acquire();
        first.put(bytes(0, 8));
        first.close();

        Buffer second = pool.acquire();
        assertArrayEquals(new byte[8], second.slice(0, 8).toArray(), "the memory should come back zeroed");
        second.close();
    }

    @Test
    public void test_the_pool_rejects_a_broken_configuration() {
        assertThrows(IllegalArgumentException.class, () -> new ByteBufPool(0), "no size");
        assertThrows(IllegalArgumentException.class, () -> new ByteBufPool(-1), "negative size");
        assertThrows(
            IllegalArgumentException.class,
            () -> new ByteBufPool(null, 8),
            "no allocator"
        );
        assertThrows(IllegalArgumentException.class, () -> new ByteBufPool(null, 8, 1, true), "no allocator");
        assertThrows(IllegalArgumentException.class, () -> new ByteBufPool(null, 8, 1, true), "no allocator");
        assertThrows(IllegalArgumentException.class, () -> new ByteBufPool(null, 8, -1, true), "negative cap");
        assertThrows(
            IllegalArgumentException.class,
            () -> new ByteBufPool(null, 8, 0, false),
            "a pool that does not grow needs a cap"
        );
    }
}
