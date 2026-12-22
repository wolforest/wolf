package cn.coderule.common.io.buffer;

import cn.coderule.common.io.buffer.impl.ByteBufBuffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.IllegalReferenceCountException;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BufferTest {

    /** a buffer of the type that owns its storage, SEGMENT and BYTEBUF included */
    private static Buffer owned(BufferType type, int capacity) {
        return Buffers.allocate(type, capacity);
    }

    /** the bytes from, from included to to excluded */
    private static byte[] bytes(int from, int to) {
        byte[] bytes = new byte[to - from];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (from + i);
        }
        return bytes;
    }

    /** the whole content of the ByteBuffer, whatever its position and limit */
    private static byte[] content(ByteBuffer buffer) {
        byte[] content = new byte[buffer.capacity()];
        buffer.duplicate().clear().get(0, content, 0, content.length);
        return content;
    }

    private static void assertContent(byte[] expected, Buffer buffer, String message) {
        assertEquals(expected.length, buffer.remaining(), message + ": length");
        assertArrayEquals(expected, buffer.toArray(), message + ": content");
    }

    // ------------------------------------------------------------------------
    // create
    // ------------------------------------------------------------------------

    @Test
    public void test_allocate_creates_zeroed_heap_storage() {
        Buffer buffer = Buffers.allocate(8);

        assertEquals(BufferType.ARRAY, buffer.type(), "allocate should use the heap");
        assertEquals(8, buffer.capacity(), "allocate should honor the capacity");
        assertEquals(0, buffer.position(), "a new buffer should start at position 0");
        assertEquals(8, buffer.limit(), "a new buffer should be limited to the capacity");
        assertTrue(buffer.hasArray(), "heap storage should expose its array");
        assertFalse(buffer.isDirect(), "heap storage is not direct");
        assertFalse(buffer.isReadOnly(), "an allocated buffer should be writable");
        assertEquals(ByteOrder.BIG_ENDIAN, buffer.order(), "a new buffer should be big-endian");
        assertContent(new byte[8], buffer, "a new buffer should be zeroed");
    }

    @Test
    public void test_allocate_direct_follows_the_jdk() {
        Buffer buffer = Buffers.allocateDirect(8);

        BufferType expected = BufferType.SEGMENT.isSupported() ? BufferType.SEGMENT : BufferType.BUFFER;
        assertEquals(expected, buffer.type(), "allocateDirect should use a segment where the runtime has it, else a direct ByteBuffer");
        assertTrue(buffer.isDirect(), "allocateDirect should be off-heap");
        assertFalse(buffer.hasArray(), "off-heap storage has no array");
        assertEquals(8, buffer.capacity(), "allocateDirect should honor the capacity");
    }

    @Test
    public void test_every_type_starts_zeroed_and_empty() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);

            assertEquals(type, buffer.type(), type + ": type");
            assertEquals(8, buffer.capacity(), type + ": capacity");
            assertEquals(0, buffer.position(), type + ": position");
            assertEquals(8, buffer.limit(), type + ": limit");
            assertEquals(type != BufferType.ARRAY, buffer.isDirect(), type + ": isDirect");
            assertContent(new byte[8], buffer, type + ": zeroed");
        }
    }

    @Test
    public void test_create_rejects_a_negative_capacity() {
        for (BufferType type : BufferType.values()) {
            IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> Buffers.allocate(type, -1)
            );

            assertEquals("negative capacity: -1", exception.getMessage(), type + ": message");
        }
    }

    @Test
    public void test_create_rejects_a_null_type() {
        NullPointerException exception = assertThrows(
            NullPointerException.class,
            () -> Buffers.allocate(null, 8)
        );

        assertEquals("type", exception.getMessage(), "the null type should be named");
    }

    @Test
    public void test_segment_is_offered_only_where_the_foreign_api_is_final() {
        if (BufferType.SEGMENT.isSupported()) {
            assertEquals(BufferType.SEGMENT, Buffers.allocate(BufferType.SEGMENT, 8).type(), "SEGMENT should be offered where it is supported");
            return;
        }

        UnsupportedOperationException exception = assertThrows(
            UnsupportedOperationException.class,
            () -> Buffers.allocate(BufferType.SEGMENT, 8)
        );

        assertEquals("type SEGMENT is not supported on JDK " + Runtime.version().feature(), exception.getMessage(), "the JDK should be named");
    }

    // ------------------------------------------------------------------------
    // absolute accessors
    // ------------------------------------------------------------------------

    @Test
    public void test_absolute_accessors_round_trip_every_value_type() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 64);

            buffer.put(0, (byte) 1)
                .putChar(2, 'ä')
                .putShort(4, (short) -2)
                .putInt(8, -3)
                .putLong(16, -4L)
                .putFloat(24, 1.5f)
                .putDouble(32, -2.5d);

            assertEquals((byte) 1, buffer.get(0), type + ": byte");
            assertEquals('ä', buffer.getChar(2), type + ": char");
            assertEquals((short) -2, buffer.getShort(4), type + ": short");
            assertEquals(-3, buffer.getInt(8), type + ": int");
            assertEquals(-4L, buffer.getLong(16), type + ": long");
            assertEquals(1.5f, buffer.getFloat(24), type + ": float");
            assertEquals(-2.5d, buffer.getDouble(32), type + ": double");
            assertEquals(0, buffer.position(), type + ": an absolute accessor should not move the position");
        }
    }

    @Test
    public void test_absolute_accessors_reject_an_index_out_of_range() {
        Buffer buffer = Buffers.allocate(8);

        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(-1), "a negative index should be refused");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(8), "the capacity should be the bound");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.putInt(5, 1), "a value should fit between index and capacity");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.putLong(1, 1L), "a value should fit between index and capacity");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.getDouble(8), "a value at the capacity should be refused");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(3, new byte[6]), "a bulk read should fit between index and capacity");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(0, new byte[6], 0, -1), "a negative length should be refused");
    }

    // ------------------------------------------------------------------------
    // relative accessors
    // ------------------------------------------------------------------------

    @Test
    public void test_relative_accessors_round_trip_every_value_type() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 64);

            buffer.put((byte) 1)
                .putChar('ä')
                .putShort((short) -2)
                .putInt(-3)
                .putLong(-4L)
                .putFloat(1.5f)
                .putDouble(-2.5d);

            assertEquals(29, buffer.position(), type + ": the position should move past the values");

            buffer.flip();

            assertEquals((byte) 1, buffer.get(), type + ": byte");
            assertEquals('ä', buffer.getChar(), type + ": char");
            assertEquals((short) -2, buffer.getShort(), type + ": short");
            assertEquals(-3, buffer.getInt(), type + ": int");
            assertEquals(-4L, buffer.getLong(), type + ": long");
            assertEquals(1.5f, buffer.getFloat(), type + ": float");
            assertEquals(-2.5d, buffer.getDouble(), type + ": double");
            assertFalse(buffer.hasRemaining(), type + ": the position should be at the limit");
        }
    }

    @Test
    public void test_relative_accessors_fail_on_underflow_and_overflow() {
        Buffer buffer = Buffers.allocate(3);

        assertThrows(BufferOverflowException.class, () -> buffer.putInt(1), "a value should fit between position and limit");
        assertEquals(0, buffer.position(), "a refused write should not move the position");

        buffer.put((byte) 1).put((byte) 2).put((byte) 3);

        assertThrows(BufferOverflowException.class, () -> buffer.put((byte) 4), "a full buffer should refuse a write");
        assertThrows(BufferOverflowException.class, () -> buffer.put(new byte[1]), "a full buffer should refuse a bulk write");
        buffer.flip();
        buffer.get();
        buffer.get();
        assertThrows(BufferUnderflowException.class, () -> buffer.getShort(), "a value should fit between position and limit");
        assertEquals(2, buffer.position(), "a refused read should not move the position");
        buffer.get();
        assertThrows(BufferUnderflowException.class, () -> buffer.get(), "an empty buffer should refuse a read");
        assertThrows(BufferUnderflowException.class, () -> buffer.get(new byte[1]), "an empty buffer should refuse a bulk read");
    }

    @Test
    public void test_relative_accessors_follow_the_limit_and_absolute_ones_the_capacity() {
        Buffer buffer = Buffers.allocate(16).limit(3);

        buffer.put((byte) 1).put((byte) 2).put((byte) 3);

        assertThrows(BufferOverflowException.class, () -> buffer.put((byte) 4), "the limit should bound a relative write, not the capacity");
        assertEquals(3, buffer.position(), "the position should be at the limit");

        assertSame(buffer, buffer.putInt(12, 0x04030201), "an absolute write past the limit should be allowed");

        assertEquals(4, buffer.get(12), "the absolute write should be visible");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.putInt(13, 1), "the capacity should bound an absolute write");
    }

    @Test
    public void test_bulk_accessors_round_trip() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);

            buffer.put(bytes(0, 8)).put(bytes(0, 20), 8, 4);

            assertContent(bytes(0, 12), buffer.flip(), type + ": a whole array and a range of an array");
            assertArrayEquals(bytes(8, 12), buffer.slice(8, 4).toArray(), type + ": the range of the array should be counted from its offset");

            byte[] whole = new byte[3];
            byte[] range = new byte[6];
            buffer.get(whole).get(range, 2, 4);

            assertArrayEquals(bytes(0, 3), whole, type + ": a whole array");
            assertArrayEquals(new byte[] {0, 0, 3, 4, 5, 6}, range, type + ": a range of an array should be written from its offset");
            assertEquals(7, buffer.position(), type + ": the position should move past both reads");

            byte[] absolute = new byte[6];
            buffer.get(8, absolute, 2, 4);

            assertArrayEquals(new byte[] {0, 0, 8, 9, 10, 11}, absolute, type + ": the absolute bulk read should write from the offset");
            assertEquals(7, buffer.position(), type + ": the absolute bulk read should not move the position");
        }
    }

    @Test
    public void test_absolute_bulk_accessors_round_trip_whole_arrays() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);

            buffer.put(2, bytes(0, 4));
            buffer.put(6, bytes(4, 6));

            byte[] read = new byte[4];
            buffer.get(2, read);

            assertArrayEquals(bytes(0, 4), read, type + ": the absolute bulk read");
            assertEquals(4, buffer.get(6), type + ": the absolute bulk write");
            assertEquals(5, buffer.get(7), type + ": the absolute bulk write");
            assertEquals(0, buffer.position(), type + ": the absolute bulk accessors should not move the position");
        }
    }

    @Test
    public void test_bulk_accessors_reject_a_range_beyond_the_array() {
        Buffer buffer = Buffers.allocate(8);
        byte[] small = new byte[3];

        assertThrows(IndexOutOfBoundsException.class, () -> buffer.put(small, 1, 3), "the source range should be within the array");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.put(small, 0, -1), "a negative length should be refused");
        assertEquals(0, buffer.position(), "a refused bulk write should not move the position");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(small, 1, 3), "the destination range should be within the array");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.put(6, small, 0, 4), "the bytes should fit between index and capacity");
    }

    @Test
    public void test_put_copies_from_a_byte_buffer() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            ByteBuffer source = ByteBuffer.wrap(bytes(0, 8));
            source.position(2).limit(6);

            buffer.put(source);

            assertArrayEquals(bytes(2, 6), buffer.slice(0, 4).toArray(), type + ": what remains of the source");
            assertEquals(4, buffer.position(), type + ": the position should move past the copy");
            assertEquals(6, source.position(), type + ": the position of the source should move past the copy too");

            source.clear();
            buffer.clear();
            buffer.put(1, source, 5, 3);

            assertArrayEquals(bytes(5, 8), buffer.slice(1, 3).toArray(), type + ": the absolute copy counts from the start of the source");
            assertEquals(0, buffer.position(), type + ": the absolute copy should not move the position");
            assertEquals(0, source.position(), type + ": the absolute copy should not move the position of the source");

            buffer.clear();
            source.position(2).limit(6);
            buffer.put(1, source);

            assertArrayEquals(bytes(2, 6), buffer.slice(1, 4).toArray(), type + ": the absolute copy takes what remains of the source");
            assertEquals(0, buffer.position(), type + ": the absolute copy should not move the position");
            assertEquals(2, source.position(), type + ": the absolute copy should not move the position of the source");
        }
    }

    @Test
    public void test_put_from_a_byte_buffer_fails_on_overflow() {
        Buffer buffer = Buffers.allocate(3);
        ByteBuffer source = ByteBuffer.allocate(4);

        assertThrows(BufferOverflowException.class, () -> buffer.put(source), "the bytes should fit between position and limit");
        assertEquals(0, buffer.position(), "the position of the buffer should not move");
        assertEquals(0, source.position(), "the position of the source should not move");
    }

    @Test
    public void test_get_copies_into_a_byte_buffer() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.put(bytes(0, 8)).flip();
            buffer.position(1);
            ByteBuffer target = ByteBuffer.allocate(6);

            buffer.get(target);

            assertArrayEquals(bytes(1, 7), content(target), type + ": what fits in the target");
            assertEquals(7, buffer.position(), type + ": the position should move past the copy");
            assertEquals(6, target.position(), type + ": the position of the target should move past the copy too");

            buffer.position(0);
            target.flip();
            buffer.get(0, target, 2, 3);

            assertArrayEquals(new byte[] {1, 2, 0, 1, 2, 6}, content(target), type + ": the absolute copy writes from the index of the target");
            assertEquals(0, buffer.position(), type + ": the absolute copy should not move the position");
            assertEquals(0, target.position(), type + ": the absolute copy should not move the position of the target");

            target.limit(3);
            buffer.get(4, target);

            assertArrayEquals(new byte[] {4, 5, 6, 1, 2, 6}, content(target), type + ": the absolute copy takes what fits in the target");
            assertEquals(0, target.position(), type + ": the absolute copy should not move the position of the target");
        }
    }

    @Test
    public void test_get_copies_into_a_sliced_byte_buffer() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.put(bytes(0, 8)).flip();

            // a slice sits at a non-zero array offset: the copy must land at offset + target index
            ByteBuffer backing = ByteBuffer.allocate(10);
            backing.position(4);
            ByteBuffer target = backing.slice();

            buffer.get(0, target, 1, 4);

            assertArrayEquals(new byte[] {0, 0, 0, 0, 0, 0, 1, 2, 3, 0}, content(backing),
                type + ": the copy should land at the offset of the slice");
            assertEquals(0, buffer.position(), type + ": the absolute copy should not move the position");
        }
    }

    @Test
    public void test_get_into_a_byte_buffer_fails_on_underflow_and_a_read_only_target() {
        Buffer buffer = Buffers.allocate(3).put(bytes(0, 3)).flip();
        ByteBuffer tooSmall = ByteBuffer.allocate(4);

        assertThrows(BufferUnderflowException.class, () -> buffer.get(tooSmall), "the bytes should fit in the target");
        assertEquals(0, buffer.position(), "a refused copy should not move the position of the buffer");
        assertEquals(0, tooSmall.position(), "a refused copy should not move the position of the target");

        ByteBuffer readOnly = ByteBuffer.allocate(3).asReadOnlyBuffer();

        assertThrows(ReadOnlyBufferException.class, () -> buffer.get(readOnly), "a read-only target should be refused");
        assertThrows(ReadOnlyBufferException.class, () -> buffer.get(0, readOnly), "a read-only target should be refused");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(1, ByteBuffer.allocate(4), 0, 3), "the bytes should fit between index and capacity");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.get(0, ByteBuffer.allocate(4).limit(2), 1, 3), "the range should end within the limit of the target");
    }

    @Test
    public void test_put_copies_from_another_buffer() {
        for (BufferType sourceType : BufferType.values()) {
            for (BufferType targetType : BufferType.values()) {
                String pair = sourceType + " into " + targetType;
                Buffer source = owned(sourceType, 8);
                Buffer target = owned(targetType, 16);
                source.put(bytes(2, 7)).flip();

                target.put(source);

                assertContent(bytes(2, 7), target.flip(), pair + ": what remains of the source");
                assertEquals(5, source.position(), pair + ": the position of the source should move past the copy");
                assertFalse(source.hasRemaining(), pair + ": the source should be drained");

                target.clear();
                target.put(3, source, 1, 4);

                assertArrayEquals(bytes(3, 7), target.slice(3, 4).toArray(), pair + ": the absolute copy counts from the start of the source");
                assertEquals(0, target.position(), pair + ": the absolute copy should not move the position");
            }
        }
    }

    @Test
    public void test_put_into_itself_is_refused() {
        Buffer buffer = Buffers.allocate(8);

        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> buffer.put(buffer)
        );

        assertEquals("a buffer can not be copied into itself", exception.getMessage(), "the refusal should say why");
        assertEquals(0, buffer.position(), "a refused copy should not move the position");
    }

    @Test
    public void test_put_into_a_full_buffer_leaves_both_positions_alone() {
        Buffer source = Buffers.allocate(8).put(bytes(0, 8)).flip();
        Buffer target = Buffers.allocate(4);

        assertThrows(BufferOverflowException.class, () -> target.put(source), "the bytes should fit between position and limit");
        assertEquals(0, source.position(), "the position of the source should not move");
        assertEquals(0, target.position(), "the position of the target should not move");
    }

    @Test
    public void test_copy_between_overlapping_views_is_as_if_through_an_intermediate_array() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 1000);
            buffer.put(bytes(0, 1000));

            buffer.duplicate().put(10, buffer, 0, 100);

            assertArrayEquals(bytes(0, 100), buffer.slice(10, 100).toArray(), type + ": the copy between two views");
            assertArrayEquals(bytes(110, 120), buffer.slice(110, 10).toArray(), type + ": the bytes past the copy should not have changed");

            buffer.put(20, buffer, 10, 100);

            assertArrayEquals(bytes(0, 100), buffer.slice(20, 100).toArray(), type + ": the copy of a buffer into itself");
        }
    }

    // ------------------------------------------------------------------------
    // position and limit
    // ------------------------------------------------------------------------

    @Test
    public void test_position_and_limit_are_validated() {
        Buffer buffer = Buffers.allocate(4);

        assertThrows(IllegalArgumentException.class, () -> buffer.position(-1), "a negative position should be refused");
        assertThrows(IllegalArgumentException.class, () -> buffer.position(5), "a position beyond the limit should be refused");
        assertThrows(IllegalArgumentException.class, () -> buffer.limit(5), "a limit beyond the capacity should be refused");
        assertThrows(IllegalArgumentException.class, () -> buffer.limit(-1), "a negative limit should be refused");
        assertEquals(0, buffer.position(), "a refused position should not be set");
        assertEquals(4, buffer.limit(), "a refused limit should not be set");

        buffer.position(3).limit(2);

        assertEquals(2, buffer.position(), "a limit below the position should move the position back");
        assertEquals(0, buffer.remaining(), "nothing should remain when the position is at the limit");
        assertFalse(buffer.hasRemaining(), "nothing should remain when the position is at the limit");
    }

    @Test
    public void test_clear_flip_and_rewind() {
        Buffer buffer = Buffers.allocate(8);

        buffer.put(bytes(0, 3));
        buffer.flip();

        assertEquals(0, buffer.position(), "flip should rewind");
        assertEquals(3, buffer.limit(), "flip should limit to what was written");
        assertEquals(3, buffer.remaining(), "flip should leave what was written");

        buffer.get();
        buffer.rewind();

        assertEquals(0, buffer.position(), "rewind should rewind");
        assertEquals(3, buffer.limit(), "rewind should keep the limit");

        buffer.clear();

        assertEquals(0, buffer.position(), "clear should rewind");
        assertEquals(8, buffer.limit(), "clear should restore the limit");
        assertEquals(8, buffer.remaining(), "clear should open the whole buffer again");
        assertArrayEquals(bytes(0, 3), buffer.slice(0, 3).toArray(), "clear should not erase the content");
    }

    @Test
    public void test_compact_moves_what_remains_to_the_start() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 8)).flip();
            buffer.position(5);

            buffer.compact();

            assertEquals(3, buffer.position(), type + ": the position should be at the end of what was moved");
            assertEquals(16, buffer.limit(), type + ": the limit should be the capacity again");
            assertArrayEquals(bytes(5, 8), buffer.slice(0, 3).toArray(), type + ": what remained should be at the start");
        }
    }

    @Test
    public void test_compact_moves_nothing_when_nothing_is_in_the_way() {
        Buffer atTheStart = Buffers.allocate(8).put(bytes(0, 8)).flip();
        Buffer atTheEnd = Buffers.allocate(8).put(bytes(0, 8));

        atTheStart.compact();

        assertEquals(8, atTheStart.position(), "what remains is at the start already, so the position should be at its end");
        assertEquals(8, atTheStart.limit(), "the limit should be the capacity again");

        atTheEnd.compact();

        assertEquals(0, atTheEnd.position(), "nothing remains, so the position should be at the start");
        assertEquals(8, atTheEnd.limit(), "the limit should be the capacity again");
        assertArrayEquals(bytes(0, 8), atTheEnd.slice(0, 8).toArray(), "the content should not have moved");
    }

    @Test
    public void test_compact_moves_what_remains_when_a_view_shares_the_storage() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            Buffer view = buffer.duplicate();
            buffer.put(bytes(0, 12));

            view.position(4).limit(12);
            view.compact();

            assertArrayEquals(bytes(4, 12), buffer.slice(0, 8).toArray(), type + ": what remained of the view should be at the start of the buffer, overlap included");
            assertEquals(8, view.position(), type + ": the position of the view should be at the end of what was moved");
            assertEquals(12, buffer.position(), type + ": the position of the buffer should not move");
        }
    }

    // ------------------------------------------------------------------------
    // order
    // ------------------------------------------------------------------------

    @Test
    public void test_order_switches_the_multi_byte_values() {
        Buffer little = Buffers.allocate(8).order(ByteOrder.LITTLE_ENDIAN);

        little.putInt(0, 0x01020304);

        assertEquals(0x01020304, little.getInt(0), "a value should read back in the order it was written");
        assertArrayEquals(new byte[] {4, 3, 2, 1}, little.slice(0, 4).toArray(), "a little-endian int should be laid out low byte first");
        assertEquals(ByteOrder.LITTLE_ENDIAN, little.order(), "the order should be the one that was set");
    }

    @Test
    public void test_order_is_per_buffer() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            Buffer other = buffer.duplicate();

            other.order(ByteOrder.LITTLE_ENDIAN);

            buffer.putInt(0, 0x01020304);

            assertEquals(0x01020304, buffer.getInt(0), type + ": the buffer should keep its order");
            assertEquals(0x04030201, other.getInt(0), type + ": a view with another order should read the same bytes its own way");
            assertEquals(ByteOrder.BIG_ENDIAN, buffer.order(), type + ": setting the order of a view should not touch the buffer");
        }
    }

    @Test
    public void test_views_keep_the_order_of_the_buffer() {
        Buffer buffer = Buffers.allocate(16).order(ByteOrder.LITTLE_ENDIAN);

        assertEquals(ByteOrder.LITTLE_ENDIAN, buffer.slice(4, 4).order(), "slice should keep the order");
        assertEquals(ByteOrder.LITTLE_ENDIAN, buffer.duplicate().order(), "duplicate should keep the order");
        assertEquals(ByteOrder.LITTLE_ENDIAN, buffer.asReadOnly().order(), "asReadOnly should keep the order");
        assertEquals(ByteOrder.LITTLE_ENDIAN, buffer.asByteBuffer().order(), "asByteBuffer should keep the order");
        assertEquals(ByteOrder.LITTLE_ENDIAN, buffer.copy(4, 4).order(), "copy should keep the order");

        buffer.slice(0, 4).putInt(0, 0x01020304);
        buffer.duplicate().putShort(8, (short) 0x0506);

        assertArrayEquals(new byte[] {4, 3, 2, 1}, buffer.slice(0, 4).toArray(), "a slice should write in the order of the buffer");
        assertArrayEquals(new byte[] {6, 5}, buffer.slice(8, 2).toArray(), "a duplicate should write in the order of the buffer");
    }

    @Test
    public void test_order_rejects_null() {
        Buffer buffer = Buffers.allocate(8);

        NullPointerException exception = assertThrows(
            NullPointerException.class,
            () -> buffer.order(null)
        );

        assertEquals("order", exception.getMessage(), "the null order should be named");
    }

    // ------------------------------------------------------------------------
    // views
    // ------------------------------------------------------------------------

    @Test
    public void test_slice_shares_the_storage() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16));

            Buffer slice = buffer.slice(4, 6);

            assertEquals(type, slice.type(), type + ": type");
            assertEquals(6, slice.capacity(), type + ": capacity");
            assertEquals(0, slice.position(), type + ": position");
            assertEquals(6, slice.limit(), type + ": limit");
            assertArrayEquals(bytes(4, 10), slice.toArray(), type + ": content");

            slice.put(0, (byte) -1);

            assertEquals((byte) -1, buffer.get(4), type + ": a write through the slice should reach the buffer");
            assertEquals((byte) 10, buffer.get(10), type + ": a write through the slice should not reach past the slice");

            buffer.put(9, (byte) -2);

            assertEquals((byte) -2, slice.get(5), type + ": a write through the buffer should reach the slice");
        }
    }

    @Test
    public void test_slice_rejects_a_range_out_of_the_buffer() {
        Buffer buffer = Buffers.allocate(8);

        assertThrows(IndexOutOfBoundsException.class, () -> buffer.slice(-1, 2), "a negative index should be refused");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.slice(7, 2), "the range should end within the buffer");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.slice(0, -1), "a negative length should be refused");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.copy(7, 2), "the range of a copy should end within the buffer");
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.copy(0, -1), "the length of a copy should not be negative");
    }

    @Test
    public void test_slice_takes_what_remains() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16)).position(4).limit(10);

            Buffer slice = buffer.slice();

            assertEquals(6, slice.capacity(), type + ": capacity");
            assertEquals(0, slice.position(), type + ": position");
            assertEquals(6, slice.limit(), type + ": limit");
            assertArrayEquals(bytes(4, 10), slice.toArray(), type + ": content");
            assertEquals(4, buffer.position(), type + ": the position of the buffer should not move");
        }
    }

    @Test
    public void test_duplicate_has_its_own_position_and_limit() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.position(2).limit(6);

            Buffer duplicate = buffer.duplicate();

            assertEquals(8, duplicate.capacity(), type + ": capacity");
            assertEquals(2, duplicate.position(), type + ": position");
            assertEquals(6, duplicate.limit(), type + ": limit");

            duplicate.position(5).limit(8).put((byte) 7);

            assertEquals(2, buffer.position(), type + ": the position of the buffer should not move");
            assertEquals(6, buffer.limit(), type + ": the limit of the buffer should not move");
            assertEquals((byte) 7, buffer.get(5), type + ": a write through the duplicate should reach the buffer");
        }
    }

    @Test
    public void test_read_only_view_reads_but_never_writes() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.put(bytes(0, 8)).flip();
            Buffer view = buffer.asReadOnly();

            assertTrue(view.isReadOnly(), type + ": isReadOnly");
            assertFalse(view.hasArray(), type + ": hasArray");
            assertEquals(0, view.position(), type + ": position");
            assertEquals(8, view.limit(), type + ": limit");
            assertArrayEquals(bytes(0, 8), view.toArray(), type + ": content");
            assertSame(view, view.asReadOnly(), type + ": asReadOnly of a read-only view should be the view itself");

            assertThrows(ReadOnlyBufferException.class, () -> view.put(0, (byte) 1), type + ": absolute put");
            assertThrows(ReadOnlyBufferException.class, () -> view.put((byte) 1), type + ": relative put");
            assertThrows(ReadOnlyBufferException.class, () -> view.putInt(0, 1), type + ": absolute putInt");
            assertThrows(ReadOnlyBufferException.class, () -> view.put(new byte[1]), type + ": bulk put");
            assertThrows(ReadOnlyBufferException.class, () -> view.compact(), type + ": compact");
            assertThrows(ReadOnlyBufferException.class, () -> view.put(0, buffer), type + ": put from another buffer");
            assertThrows(ReadOnlyBufferException.class, () -> view.put(0, ByteBuffer.wrap(new byte[1])), type + ": put from a ByteBuffer");

            assertEquals(0, view.get(), type + ": a read-only view should read");
        }
    }

    @Test
    public void test_read_only_view_shares_the_cursors() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.put(bytes(0, 8));
            buffer.position(2).limit(6);

            Buffer view = buffer.asReadOnly();

            assertEquals(2, view.position(), type + ": position");
            assertEquals(6, view.limit(), type + ": limit");
            assertArrayEquals(bytes(2, 6), view.toArray(), type + ": the content from position to limit");

            view.position(3).limit(5);
            assertEquals(2, buffer.position(), type + ": the position of the buffer should not move");
            assertEquals(6, buffer.limit(), type + ": the limit of the buffer should not move");
        }
    }

    @Test
    public void test_views_of_a_read_only_buffer_are_read_only() {
        Buffer buffer = Buffers.allocate(16).asReadOnly();

        assertTrue(buffer.slice(0, 4).isReadOnly(), "slice should be read-only");
        assertTrue(buffer.duplicate().isReadOnly(), "duplicate should be read-only");
        assertFalse(buffer.slice(0, 4).hasArray(), "hasArray should be false");
        assertThrows(ReadOnlyBufferException.class, () -> buffer.slice(0, 4).put((byte) 1), "a slice of a read-only buffer should refuse a write");
    }

    @Test
    public void test_read_only_buffer_can_be_copied_from_and_out() {
        Buffer source = Buffers.allocate(8).put(bytes(0, 8)).flip().asReadOnly();
        Buffer target = Buffers.allocate(8);

        target.put(source);

        assertArrayEquals(bytes(0, 8), target.flip().toArray(), "a read-only buffer can be the source of a copy");
        assertFalse(source.hasRemaining(), "the copy should drain the source");

        source.rewind();

        assertArrayEquals(bytes(0, 8), source.copy().toArray(), "the copy of a read-only buffer holds the same bytes");
        assertFalse(source.copy().isReadOnly(), "a copy has storage of its own, so it is writable");
    }

    @Test
    public void test_as_byte_buffer_shares_the_content() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16));
            buffer.position(3);

            ByteBuffer view = buffer.asByteBuffer();

            assertEquals(16, view.capacity(), type + ": capacity");
            assertEquals(0, view.position(), type + ": position");
            assertEquals(16, view.limit(), type + ": limit");
            assertEquals(buffer.isDirect(), view.isDirect(), type + ": directness");
            assertFalse(view.isReadOnly(), type + ": read-only");

            view.put(5, (byte) -1);

            assertEquals((byte) -1, buffer.get(5), type + ": a write through the view should reach the buffer");
            assertEquals(3, buffer.position(), type + ": the position of the buffer should not move");

            ByteBuffer readOnly = buffer.asReadOnly().asByteBuffer();

            assertTrue(readOnly.isReadOnly(), type + ": the view of a read-only buffer should be read-only");
            assertThrows(ReadOnlyBufferException.class, () -> readOnly.put(0, (byte) 1), type + ": a write through the view should be refused");
        }
    }

    @Test
    public void test_as_segment_shares_the_content() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16));

            MemorySegment segment = buffer.slice(4, 6).asSegment();

            assertEquals(6, segment.byteSize(), type + ": size");
            assertEquals((byte) 4, segment.get(ValueLayout.JAVA_BYTE, 0), type + ": content");
            segment.set(ValueLayout.JAVA_BYTE, 1, (byte) -1);

            assertEquals((byte) -1, buffer.get(5), type + ": a write through the segment should reach the buffer");

            MemorySegment readOnly = buffer.asReadOnly().asSegment();

            assertTrue(readOnly.isReadOnly(), type + ": the segment of a read-only buffer should be read-only");
            // the exception is the JDK's choice: UnsupportedOperationException on JDK 21, IllegalArgumentException from JDK 25 on
            assertThrows(RuntimeException.class, () -> readOnly.set(ValueLayout.JAVA_BYTE, 0, (byte) 1), type + ": a write through the segment should be refused");
        }
    }

    // ------------------------------------------------------------------------
    // copy
    // ------------------------------------------------------------------------

    @Test
    public void test_copy_holds_what_remains_in_storage_of_the_same_type() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 12)).flip();

            Buffer copy = buffer.copy();

            assertEquals(type, copy.type(), type + ": type");
            assertEquals(12, copy.capacity(), type + ": capacity");
            assertEquals(0, copy.position(), type + ": position");
            assertEquals(12, copy.limit(), type + ": limit");
            assertFalse(copy.isReadOnly(), type + ": isReadOnly");
            assertArrayEquals(bytes(0, 12), copy.toArray(), type + ": content");
            assertEquals(12, buffer.remaining(), type + ": the copy should not drain the buffer");

            copy.put(0, (byte) -1);
            buffer.put(1, (byte) -2);

            assertEquals((byte) 0, buffer.get(0), type + ": the copy should have storage of its own");
            assertEquals((byte) 1, copy.get(1), type + ": the buffer should have storage of its own");
        }
    }

    @Test
    public void test_copy_from_an_index() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16)).position(3);

            Buffer copy = buffer.copy(4, 6);

            assertEquals(type, copy.type(), type + ": type");
            assertEquals(6, copy.capacity(), type + ": capacity");
            assertArrayEquals(bytes(4, 10), copy.toArray(), type + ": content");
        }
    }

    @Test
    public void test_to_array_returns_what_remains() {
        Buffer buffer = Buffers.allocate(8);

        buffer.put(bytes(2, 6)).flip();
        buffer.position(1);

        assertArrayEquals(bytes(3, 6), buffer.toArray(), "toArray should copy from the position to the limit");
        assertArrayEquals(new byte[0], buffer.flip().flip().toArray(), "toArray of nothing should be empty");
    }

    // ------------------------------------------------------------------------
    // array
    // ------------------------------------------------------------------------

    @Test
    public void test_array_is_the_whole_backing_array() {
        byte[] array = bytes(0, 10);
        Buffer buffer = Buffers.wrap(array, 3, 4);

        assertSame(array, buffer.array(), "array should be the array that was wrapped");
        assertEquals(3, buffer.arrayOffset(), "arrayOffset should be where the content starts");
        assertEquals(4, buffer.capacity(), "capacity should be the length");
        assertArrayEquals(bytes(3, 7), buffer.toArray(), "content");
    }

    @Test
    public void test_array_is_refused_without_an_accessible_array() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);

            if (type == BufferType.ARRAY) {
                assertTrue(buffer.hasArray(), type + ": hasArray");
                assertEquals(0, buffer.arrayOffset(), type + ": arrayOffset");
                continue;
            }

            assertFalse(buffer.hasArray(), type + ": hasArray");
            assertThrows(UnsupportedOperationException.class, buffer::array, type + ": array");
            assertThrows(UnsupportedOperationException.class, buffer::arrayOffset, type + ": arrayOffset");
        }
    }

    @Test
    public void test_array_is_refused_on_a_read_only_buffer() {
        Buffer buffer = Buffers.wrap(bytes(0, 4)).asReadOnly();

        assertThrows(ReadOnlyBufferException.class, buffer::array, "array");
        assertThrows(ReadOnlyBufferException.class, buffer::arrayOffset, "arrayOffset");
    }

    // ------------------------------------------------------------------------
    // wrap
    // ------------------------------------------------------------------------

    @Test
    public void test_wrap_shares_the_array() {
        byte[] array = new byte[8];

        Buffer buffer = Buffers.wrap(array);

        assertEquals(BufferType.ARRAY, buffer.type(), "type");
        assertEquals(8, buffer.capacity(), "capacity");
        assertEquals(0, buffer.arrayOffset(), "arrayOffset");
        buffer.put(2, (byte) 7);

        assertEquals(7, array[2], "a write through the buffer should reach the array");
        array[3] = 9;

        assertEquals(9, buffer.get(3), "a write to the array should reach the buffer");
    }

    @Test
    public void test_wrap_rejects_null_and_a_range_beyond_the_array() {
        assertThrows(IndexOutOfBoundsException.class, () -> Buffers.wrap(new byte[3], 1, 3), "the range should end within the array");
        assertThrows(IndexOutOfBoundsException.class, () -> Buffers.wrap(new byte[3], -1, 1), "a negative offset should be refused");
        assertThrows(NullPointerException.class, () -> Buffers.wrap((byte[]) null), "a null array should be refused");
        assertThrows(NullPointerException.class, () -> Buffers.wrap((ByteBuffer) null), "a null ByteBuffer should be refused");
    }

    @Test
    public void test_wrap_of_a_heap_byte_buffer_keeps_its_array() {
        ByteBuffer heap = ByteBuffer.wrap(bytes(0, 8));
        heap.position(2).limit(6);

        Buffer buffer = Buffers.wrap(heap);

        assertEquals(BufferType.ARRAY, buffer.type(), "type");
        assertFalse(buffer.isDirect(), "isDirect");
        assertEquals(4, buffer.capacity(), "capacity should be what remains");
        assertEquals(2, buffer.arrayOffset(), "arrayOffset should be where what remains starts");
        assertArrayEquals(bytes(2, 6), buffer.toArray(), "content should be what remains");
        buffer.put(0, (byte) -1);

        assertEquals((byte) -1, heap.get(2), "a write through the buffer should reach the ByteBuffer");
        assertEquals(2, heap.position(), "the position of the ByteBuffer should not move");
        assertEquals(6, heap.limit(), "the limit of the ByteBuffer should not move");
    }

    @Test
    public void test_wrap_of_a_byte_buffer_without_an_array() {
        ByteBuffer direct = ByteBuffer.allocateDirect(8);
        direct.put(bytes(0, 8));
        direct.position(1).limit(7);

        Buffer buffer = Buffers.wrap(direct);

        assertEquals(BufferType.BUFFER, buffer.type(), "type");
        assertTrue(buffer.isDirect(), "isDirect");
        assertFalse(buffer.isReadOnly(), "isReadOnly");
        assertEquals(6, buffer.capacity(), "capacity should be what remains");
        assertArrayEquals(bytes(1, 7), buffer.toArray(), "content should be what remains");
        assertEquals(1, direct.position(), "the position of the ByteBuffer should not move");

        direct.position(2).limit(6);

        assertArrayEquals(bytes(1, 7), buffer.toArray(), "the buffer should keep the bytes it took, whatever happens to the ByteBuffer later");
    }

    @Test
    public void test_wrap_of_a_read_only_byte_buffer() {
        Buffer heap = Buffers.wrap(ByteBuffer.wrap(bytes(0, 4)).asReadOnlyBuffer());

        assertTrue(heap.isReadOnly(), "a read-only ByteBuffer should give a read-only buffer");
        assertFalse(heap.isDirect(), "a heap ByteBuffer without an accessible array is still on the heap");
        assertArrayEquals(bytes(0, 4), heap.toArray(), "content");
        assertThrows(UnsupportedOperationException.class, heap::array, "there is no array to get at");

        Buffer direct = Buffers.wrap(ByteBuffer.allocateDirect(4).put(bytes(0, 4)).flip().asReadOnlyBuffer());

        assertEquals(BufferType.BUFFER, direct.type(), "type");
        assertTrue(direct.isReadOnly(), "a read-only ByteBuffer should give a read-only buffer");
        assertTrue(direct.isDirect(), "isDirect");
        assertArrayEquals(bytes(0, 4), direct.toArray(), "content should be what remains");
        assertThrows(ReadOnlyBufferException.class, () -> direct.put(0, (byte) 1), "a write should be refused");
    }

    // ------------------------------------------------------------------------
    // close
    // ------------------------------------------------------------------------

    @Test
    public void test_close_makes_the_owner_and_its_views_unusable() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            Buffer slice = buffer.slice(0, 4);
            Buffer duplicate = buffer.duplicate();
            Buffer readOnly = buffer.asReadOnly();

            buffer.close();
            buffer.close();

            for (Buffer closed : new Buffer[] {buffer, slice, duplicate, readOnly}) {
                String name = type + " " + closed;
                assertThrows(IllegalStateException.class, () -> closed.get(0), name + ": absolute get");
                assertThrows(IllegalStateException.class, closed::get, name + ": relative get");
                assertThrows(IllegalStateException.class, () -> closed.put(0, (byte) 1), name + ": absolute put");
                assertThrows(IllegalStateException.class, closed::capacity, name + ": capacity");
                assertThrows(IllegalStateException.class, closed::position, name + ": position");
                assertThrows(IllegalStateException.class, closed::remaining, name + ": remaining");
                assertThrows(IllegalStateException.class, () -> closed.clear(), name + ": clear");
                assertThrows(IllegalStateException.class, () -> closed.slice(0, 1), name + ": slice");
                assertThrows(IllegalStateException.class, closed::duplicate, name + ": duplicate");
                assertThrows(IllegalStateException.class, closed::asByteBuffer, name + ": asByteBuffer");
                assertThrows(IllegalStateException.class, closed::asSegment, name + ": asSegment");
                assertThrows(IllegalStateException.class, closed::copy, name + ": copy");
                assertThrows(IllegalStateException.class, closed::toArray, name + ": toArray");
                assertThrows(IllegalStateException.class, () -> closed.order(ByteOrder.BIG_ENDIAN), name + ": order");
                assertThrows(IllegalStateException.class, () -> Buffers.allocate(1).put(0, closed), name + ": put from a closed buffer");
                assertThrows(IllegalStateException.class, () -> Buffers.allocate(1).put(closed), name + ": relative put from a closed buffer");

                closed.close();
            }

            assertTrue(readOnly.isReadOnly(), type + ": the properties should not need the storage");
            assertEquals(type, readOnly.type(), type + ": the type should not need the storage");
        }
    }

    @Test
    public void test_closing_a_view_leaves_the_buffer_and_the_other_views_alone() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 8);
            buffer.put(bytes(0, 8)).flip();
            Buffer kept = buffer.slice(0, 4);

            buffer.slice(4, 4).close();
            buffer.duplicate().close();
            buffer.asReadOnly().close();

            assertEquals(8, buffer.capacity(), type + ": the buffer should not be closed by the closing of a view");
            assertArrayEquals(bytes(0, 8), buffer.toArray(), type + ": the buffer should still work");
            assertArrayEquals(bytes(0, 4), kept.toArray(), type + ": a view should not be closed by the closing of another view");
        }
    }

    @Test
    public void test_close_of_a_wrapped_buffer_frees_nothing() {
        byte[] array = bytes(0, 8);
        Buffer buffer = Buffers.wrap(array);
        Buffer slice = buffer.slice(2, 4);

        buffer.close();

        assertThrows(IllegalStateException.class, buffer::get, "the closed buffer should be unusable");
        assertArrayEquals(bytes(2, 6), slice.toArray(), "the array is not owned, so its other views should still work");
        assertArrayEquals(bytes(0, 8), array, "the array should not be touched");
    }

    @Test
    public void test_close_of_a_wrapped_byte_buffer_leaves_it_alone() {
        ByteBuffer direct = ByteBuffer.allocateDirect(8).put(bytes(0, 8));
        direct.position(0);

        Buffers.wrap(direct).close();

        assertArrayEquals(bytes(0, 8), Buffers.wrap(direct).toArray(), "the storage is not owned, so wrapping the ByteBuffer again should see the same bytes");
    }

    @Test
    public void test_views_of_a_closed_segment_are_refused_by_the_jdk_too() {
        Buffer buffer = owned(BufferType.SEGMENT, 8);
        ByteBuffer byteBuffer = buffer.asByteBuffer();
        MemorySegment segment = buffer.asSegment();

        buffer.close();

        assertThrows(IllegalStateException.class, () -> byteBuffer.get(0), "a ByteBuffer view of a closed segment should fail");
        assertThrows(IllegalStateException.class, () -> segment.get(ValueLayout.JAVA_BYTE, 0), "a segment view of a closed segment should fail");
    }

    // ------------------------------------------------------------------------
    // zero
    // ------------------------------------------------------------------------

    @Test
    public void test_zero_clears_the_whole_buffer_without_moving_the_cursor() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16)).position(3).limit(9);

            assertSame(buffer, buffer.zero(), "zero should return the buffer");

            assertArrayEquals(new byte[16], buffer.slice(0, 16).toArray(), type + ": the whole buffer should be zero");
            assertEquals(3, buffer.position(), type + ": the position should not move");
            assertEquals(9, buffer.limit(), type + ": the limit should not move");
        }
    }

    @Test
    public void test_zero_of_a_slice_only_covers_the_slice() {
        for (BufferType type : BufferType.values()) {
            Buffer buffer = owned(type, 16);
            buffer.put(bytes(0, 16));

            buffer.slice(4, 4).zero();

            assertArrayEquals(bytes(0, 4), buffer.slice(0, 4).toArray(), type + ": the bytes before the slice");
            assertArrayEquals(new byte[4], buffer.slice(4, 4).toArray(), type + ": the slice");
            assertArrayEquals(bytes(8, 16), buffer.slice(8, 8).toArray(), type + ": the bytes after the slice");
        }
    }

    @Test
    public void test_zero_is_refused_on_a_read_only_or_closed_buffer() {
        Buffer readOnly = Buffers.allocate(4).asReadOnly();

        assertThrows(ReadOnlyBufferException.class, readOnly::zero, "read-only");

        Buffer closed = Buffers.allocate(4);
        closed.close();

        assertThrows(IllegalStateException.class, closed::zero, "closed");
    }

    // ------------------------------------------------------------------------
    // netty ByteBuf
    // ------------------------------------------------------------------------

    @Test
    public void test_wrap_of_a_byte_buf_shares_the_content() {
        ByteBuf byteBuf = Unpooled.buffer(8);
        Buffer buffer = Buffers.wrap(byteBuf);

        assertEquals(BufferType.BYTEBUF, buffer.type(), "type");
        assertEquals(8, buffer.capacity(), "capacity should be the capacity of the ByteBuf");
        assertFalse(buffer.isDirect(), "Unpooled.buffer is on the heap");
        assertFalse(buffer.isReadOnly(), "isReadOnly");
        assertContent(new byte[8], buffer, "a fresh ByteBuf should be zeroed");
        assertEquals(byteBuf, ((ByteBufBuffer) buffer).byteBuf(), "the buffer should be readable through byteBuf()");

        buffer.put(bytes(0, 8)).flip();
        for (int i = 0; i < 8; i++) {
            assertEquals((byte) i, byteBuf.getByte(i), "a write through the buffer should reach the ByteBuf");
        }

        byteBuf.setByte(3, (byte) -1);
        assertEquals((byte) -1, buffer.get(3), "a write to the ByteBuf should reach the buffer");
    }

    @Test
    public void test_close_of_a_wrapped_byte_buf_touches_nothing() {
        ByteBuf byteBuf = Unpooled.buffer(8);
        byteBuf.setByte(2, (byte) 7);
        Buffer buffer = Buffers.wrap(byteBuf);
        Buffer slice = buffer.slice(2, 4);

        buffer.close();

        assertThrows(IllegalStateException.class, buffer::get, "the closed buffer should be unusable");
        assertEquals(1, byteBuf.refCnt(), "the reference count should not be touched");
        assertArrayEquals(new byte[] {7, 0, 0, 0}, slice.toArray(), "a view should still work");
        assertEquals(7, byteBuf.getByte(2), "the ByteBuf should still work");

        ByteBuf again = Unpooled.buffer(8);
        again.setByte(5, (byte) 9);
        Buffers.wrap(again).close();
        Buffer view = Buffers.wrap(again);

        assertEquals(9, view.get(5), "wrapping the ByteBuf again should see the same bytes");
        assertEquals(1, again.refCnt(), "the reference count should not be touched");
    }

    @Test
    public void test_allocated_byte_buf_is_released_on_close() {
        Buffer buffer = Buffers.allocate(BufferType.BYTEBUF, 8);
        ByteBuf byteBuf = ((ByteBufBuffer) buffer).byteBuf();

        assertEquals(1, byteBuf.refCnt(), "allocate should hold one reference");
        assertTrue(byteBuf.isDirect(), "allocate(BYTEBUF) should be direct: the heap case is ARRAY");
        assertContent(new byte[8], buffer, "a fresh ByteBuf should be zeroed");

        buffer.put(bytes(0, 8));
        buffer.close();

        assertEquals(0, byteBuf.refCnt(), "close should release the reference");
        assertThrows(IllegalStateException.class, buffer::get, "the closed buffer should be unusable");
        assertThrows(IllegalReferenceCountException.class, () -> byteBuf.getByte(0), "a released ByteBuf should be unusable");

        buffer.close();
        assertEquals(0, byteBuf.refCnt(), "close should stay idempotent");
    }

    @Test
    public void test_views_of_a_byte_buf_share_the_storage() {
        Buffer buffer = Buffers.allocate(BufferType.BYTEBUF, 16);
        buffer.put(bytes(0, 16));
        ByteBuf byteBuf = ((ByteBufBuffer) buffer).byteBuf();

        Buffer slice = buffer.slice(4, 6);
        assertEquals(BufferType.BYTEBUF, slice.type(), "slice should stay a ByteBufBuffer");
        assertArrayEquals(bytes(4, 10), slice.toArray(), "slice content");
        slice.put(0, (byte) -1);

        assertEquals((byte) -1, buffer.get(4), "a write through the slice should reach the buffer");
        assertEquals((byte) -1, byteBuf.getByte(4), "a write through the slice should reach the ByteBuf");

        Buffer readOnly = buffer.asReadOnly();
        assertTrue(readOnly.asByteBuffer().isReadOnly(), "the ByteBuffer view of a read-only buffer should be read-only");
        assertTrue(readOnly.asSegment().isReadOnly(), "the segment of a read-only buffer should be read-only");

        Buffer copy = buffer.flip().copy();
        assertEquals(BufferType.BYTEBUF, copy.type(), "copy should stay a ByteBufBuffer");
        assertNotSame(((ByteBufBuffer) copy).byteBuf(), byteBuf, "copy should hold a ByteBuf of its own");
    }

    @Test
    public void test_a_composite_byte_buf_works_natively() {
        CompositeByteBuf composite = Unpooled.compositeBuffer();
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(0, 4)));
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(4, 8)));

        Buffer buffer = Buffers.wrap(composite);

        assertEquals(8, buffer.capacity(), "capacity should be the capacity of the composite");
        buffer.put(0, bytes(0, 8), 1, 4);
        buffer.put(4, bytes(0, 8), 1, 4);

        byte[] written = new byte[] {1, 2, 3, 4, 1, 2, 3, 4};
        assertArrayEquals(written, contentOf(composite), "a write through the buffer should reach the composite");
        assertArrayEquals(written, buffer.toArray(), "the content should read back across the components");
        assertArrayEquals(new byte[] {1, 2, 3, 4}, buffer.slice(4, 4).toArray(), "a slice across the components");

        UnsupportedOperationException exception = assertThrows(
            UnsupportedOperationException.class,
            buffer::asByteBuffer
        );

        assertTrue(exception.getMessage().contains("composite"), "only the single-ByteBuffer views are refused");
    }

    /** the whole readable content of the composite */
    private static byte[] contentOf(CompositeByteBuf composite) {
        byte[] content = new byte[composite.readableBytes()];
        composite.getBytes(0, content, 0, content.length);
        return content;
    }

    @Test
    public void test_a_composite_source_position_advances_once() {
        CompositeByteBuf composite = Unpooled.compositeBuffer();
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(0, 4)));
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(4, 8)));
        Buffer src = Buffers.wrap(composite);

        try {
            // a composite has no single nio view, so every dst but ByteBuf takes the fallback path
            for (BufferType dstType : BufferType.values()) {
                Buffer dst = Buffers.allocate(dstType, 8);
                src.position(4);
                dst.put(src);

                assertEquals(8, src.position(), dstType + " src advances by the copied length only");
                assertEquals(4, dst.position(), dstType + " dst position");
                for (int i = 0; i < 4; i++) {
                    assertEquals((byte) (i + 4), dst.get(i), dstType + " content at " + i);
                }
                dst.close();
            }
        } finally {
            src.close();
        }
    }

    @Test
    public void test_absolute_put_from_a_composite_source_takes_the_fallback() {
        CompositeByteBuf composite = Unpooled.compositeBuffer();
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(0, 4)));
        composite.addComponent(true, Unpooled.wrappedBuffer(bytes(4, 8)));
        Buffer src = Buffers.wrap(composite);

        try {
            // a composite has no single nio view, so every dst but ByteBuf takes the fallback path
            for (BufferType dstType : BufferType.values()) {
                Buffer dst = Buffers.allocate(dstType, 8);
                dst.put(3, src, 5, 2);

                assertEquals(0, dst.position(), dstType + " dst position");
                assertEquals(0, src.position(), dstType + " src position");
                for (int i = 0; i < 2; i++) {
                    assertEquals((byte) (i + 5), dst.get(3 + i), dstType + " content at " + i);
                }
                dst.close();
            }
        } finally {
            src.close();
        }
    }

    // ------------------------------------------------------------------------
    // misc
    // ------------------------------------------------------------------------

    @Test
    public void test_to_string_describes_the_buffer() {
        Buffer buffer = Buffers.allocate(8);
        buffer.position(2).limit(6);

        assertEquals("Buffer[type=ARRAY, capacity=8, position=2, limit=6]", buffer.toString(), "a plain buffer");

        Buffer readOnly = buffer.slice(2, 2).asReadOnly();
        readOnly.close();

        assertEquals(
            "Buffer[type=ARRAY, capacity=2, position=0, limit=2, read-only, closed]",
            readOnly.toString(),
            "a closed read-only view"
        );
    }

    @Test
    public void test_buffers_are_compared_by_identity() {
        Buffer one = Buffers.allocate(4).put(bytes(0, 4)).flip();
        Buffer two = Buffers.allocate(4).put(bytes(0, 4)).flip();

        assertNotSame(one, two, "two buffers are two objects");
        assertNotEquals(one, two, "there is no content based equals");
    }
}
