package cn.coderule.common.io.buffer.pool;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.BufferType;
import cn.coderule.common.io.buffer.Buffers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DirectPoolTest {

    private static byte[] bytes(int from, int to) {
        byte[] bytes = new byte[to - from];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (from + i);
        }
        return bytes;
    }

    @Test
    public void test_acquire_hands_out_a_clean_cursor_over_a_whole_cell() {
        try (DirectPool pool = new DirectPool(2, 8)) {
            Buffer buffer = pool.acquire();

            assertEquals(BufferType.BUFFER, buffer.type(), "the pool hands out direct byte buffer buffers");
            assertEquals(8, buffer.capacity(), "capacity should be the cell size");
            assertEquals(0, buffer.position(), "position should be clean");
            assertEquals(8, buffer.limit(), "limit should be the cell size");
            assertFalse(buffer.isReadOnly(), "isReadOnly");
            assertTrue(buffer.isDirect(), "direct cells are direct");
            assertFalse(buffer.hasArray(), "direct cells have no array");

            buffer.close();
        }
    }

    @Test
    public void test_close_returns_the_cell_and_the_residue_stays() {
        DirectPool pool = new DirectPool(1, 8);
        Buffer first = pool.acquire();

        first.put(bytes(0, 8));
        first.close();
        first.close();

        Buffer second = pool.acquire();

        assertEquals(0, second.position(), "the cursor should be clean again");
        assertArrayEquals(bytes(0, 8), second.toArray(), "the cell keeps the residue of its previous use");

        second.close();
        pool.close();
    }

    @Test
    public void test_views_die_when_the_pooled_buffer_is_returned() {
        try (DirectPool pool = new DirectPool(1, 8)) {
            Buffer buffer = pool.acquire();
            Buffer slice = buffer.slice(2, 4);
            Buffer duplicate = buffer.duplicate();
            Buffer readOnly = buffer.asReadOnly();

            buffer.close();

            for (Buffer view : new Buffer[] {slice, duplicate, readOnly}) {
                assertThrows(IllegalStateException.class, view::get, view + " should be unusable after the return");
            }

            Buffer next = pool.acquire();
            next.put(0, (byte) 9);
            assertEquals(9, next.get(0), "the returned cell should be usable again through the next buffer");
            next.close();
        }
    }

    @Test
    public void test_an_exhausted_pool_grows_a_non_pooled_buffer() {
        DirectPool pool = new DirectPool(1, 8);
        Buffer pooled = pool.acquire();
        pooled.put(bytes(0, 8));

        Buffer grown = pool.acquire();
        assertEquals(8, grown.capacity(), "the grown buffer should carry the cell size");
        assertEquals(BufferType.BUFFER, grown.type(), "the grown buffer should stay of the same type");
        grown.put(bytes(10, 18));
        grown.close();

        assertThrows(IllegalStateException.class, grown::get, "the grown storage should be freed by its own close");

        pooled.close();

        Buffer again = pool.acquire();
        assertArrayEquals(bytes(0, 8), again.toArray(), "the grown buffer should not have touched the pooled cell");
        again.close();
        pool.close();
    }

    @Test
    public void test_a_pool_that_does_not_grow_fails_fast_when_exhausted() {
        DirectPool pool = new DirectPool(1, 8, false);
        Buffer buffer = pool.acquire();

        IllegalStateException exception = assertThrows(
            IllegalStateException.class,
            pool::acquire
        );

        assertEquals("pool exhausted: all 1 cells are out", exception.getMessage(), "the refusal should say why");

        buffer.close();

        Buffer again = assertDoesNotThrow(pool::acquire, "a returned cell should make room again");
        again.close();
        pool.close();
    }

    @Test
    public void test_two_cells_are_independent() {
        try (DirectPool pool = new DirectPool(2, 4)) {
            Buffer one = pool.acquire();
            Buffer two = pool.acquire();

            one.put(bytes(0, 4));
            two.putInt(0, 0x01020304);

            assertArrayEquals(bytes(0, 4), one.flip().toArray(), "the first cell");
            assertEquals(0x01020304, two.getInt(0), "the second cell");
            assertNotEquals(one.asSegment().address(), two.asSegment().address(), "two cells are two memories");

            one.close();
            two.close();
        }
    }

    @Test
    public void test_recycle_only_takes_its_own_buffers_and_only_once() {
        DirectPool pool = new DirectPool(1, 8);
        Buffer mine = pool.acquire();
        Buffer foreign = Buffers.allocate(8);
        DirectPool other = new DirectPool(1, 8);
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

        assertTrue(twice.getMessage().contains("returned already"), "a returned cell is refused twice");

        Buffer again = pool.acquire();
        again.close();
        pool.close();

        theirs.close();
        other.close();
    }

    @Test
    public void test_the_pool_refuses_to_close_while_cells_are_out() {
        DirectPool pool = new DirectPool(2, 8);
        Buffer one = pool.acquire();
        Buffer two = pool.acquire();

        IllegalStateException exception = assertThrows(
            IllegalStateException.class,
            pool::close
        );

        assertEquals("2 cells are still out; return them before closing the pool", exception.getMessage(), "the leak should be named");

        one.close();

        assertThrows(IllegalStateException.class, pool::close, "one cell is still out");

        two.close();
        pool.close();
        pool.close();

        assertThrows(IllegalStateException.class, pool::acquire, "a closed pool should hand nothing out");
    }

    @Test
    public void test_zero_on_recycle_cleans_the_cell() {
        DirectPool pool = new DirectPool(1, 8, true, true);
        Buffer first = pool.acquire();
        first.put(bytes(0, 8));
        first.close();

        Buffer second = pool.acquire();
        assertArrayEquals(new byte[8], second.toArray(), "the cell should come back zeroed");
        second.close();
        pool.close();
    }

    @Test
    public void test_zero_on_recycle_clears_a_cell_larger_than_the_zero_block() {
        // a cell beyond the 4 KiB zero block is wiped in one memset
        try (DirectPool pool = new DirectPool(1, 1 << 13, true, true)) {
            Buffer first = pool.acquire();
            first.put(0, (byte) 1);
            first.put(first.capacity() - 1, (byte) 1);
            first.close();

            Buffer second = pool.acquire();
            assertEquals(0, second.get(0), "the head of the cell should be zeroed");
            assertEquals(0, second.get(second.capacity() - 1), "the tail of the cell should be zeroed");
            second.close();
        }
    }

    @Test
    public void test_recycle_refuses_a_same_type_cell_the_pool_never_lent() {
        try (DirectPool pool = new DirectPool(1, 8)) {
            // direct storage, but never lent by a pool: the refusal must be the documented
            // IllegalArgumentException, not an AssertionError from the cell accessor
            Buffer foreign = Buffers.allocate(BufferType.BUFFER, 8);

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
        try (DirectPool pool = new DirectPool(1, 8)) {
            Buffer buffer = pool.acquire();
            pool.recycle(buffer);

            assertDoesNotThrow(buffer::close, "closing an already returned cell is a no-op");

            Buffer again = pool.acquire();
            assertEquals(8, again.capacity(), "the cell is lent out again exactly once");
            again.close();
        }
    }

    @Test
    public void test_the_pool_rejects_a_broken_configuration() {
        assertThrows(IllegalArgumentException.class, () -> new DirectPool(0, 8), "no cells");
        assertThrows(IllegalArgumentException.class, () -> new DirectPool(1, 0), "no size");
    }
}
