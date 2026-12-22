package cn.coderule.common.io.buffer;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * cross-type copies: put(Buffer) and put(int, Buffer, srcIndex, length) for every
 * dst/src type pair, through the absolute bulk paths without a temporary array.
 */
class CrossTypeCopyTest {

    private static final BufferType[] TYPES = {
        BufferType.ARRAY, BufferType.BUFFER, BufferType.SEGMENT, BufferType.BYTEBUF
    };

    private static Buffer allocate(BufferType type, int size) {
        return Buffers.allocate(type, size);
    }

    private static Buffer filled(BufferType type, int size) {
        Buffer src = allocate(type, size);
        for (int i = 0; i < size; i++) {
            src.put(i, (byte) i);
        }
        return src;
    }

    private final Map<BufferType, Buffer> sources = new EnumMap<>(BufferType.class);

    private Buffer source(BufferType type, int size) {
        return sources.computeIfAbsent(type, t -> filled(t, size));
    }

    @AfterEach
    void closeTheSources() {
        sources.values().forEach(Buffer::close);
        sources.clear();
    }

    @Test
    void test_relative_put_across_every_type_pair() {
        int size = 16;
        for (BufferType dstType : TYPES) {
            for (BufferType srcType : TYPES) {
                Buffer src = source(srcType, size);
                Buffer dst = allocate(dstType, size);

                src.position(4);
                dst.put(src);

                assertEquals(size - 4, dst.position(), dstType + " <- " + srcType + " dst position");
                assertEquals(size, src.position(), dstType + " <- " + srcType + " src position");
                for (int i = 0; i < size - 4; i++) {
                    assertEquals((byte) (i + 4), dst.get(i),
                        dstType + " <- " + srcType + " content at " + i);
                }
                dst.close();
            }
        }
    }

    @Test
    void test_absolute_put_across_every_type_pair() {
        int size = 16;
        for (BufferType dstType : TYPES) {
            for (BufferType srcType : TYPES) {
                Buffer src = source(srcType, size);
                Buffer dst = allocate(dstType, size);

                dst.put(3, src, 5, 7);

                assertEquals(0, dst.position(), dstType + " <- " + srcType + " dst position");
                assertEquals(0, src.position(), dstType + " <- " + srcType + " src position");
                for (int i = 0; i < 7; i++) {
                    assertEquals((byte) (i + 5), dst.get(3 + i),
                        dstType + " <- " + srcType + " content at " + (3 + i));
                }
                dst.close();
            }
        }
    }

    @Test
    void test_relative_get_into_byte_buffer_across_types() {
        for (BufferType srcType : TYPES) {
            Buffer src = source(srcType, 16);
            java.nio.ByteBuffer nio = java.nio.ByteBuffer.allocate(8);

            src.position(2);
            src.get(nio);

            assertEquals(10, src.position(), srcType + " src position");
            for (int i = 0; i < 8; i++) {
                assertEquals((byte) (i + 2), nio.get(i), srcType + " content at " + i);
            }
        }
    }

    @Test
    void test_absolute_put_refuses_a_closed_source() {
        int size = 16;
        for (BufferType srcType : TYPES) {
            Buffer src = filled(srcType, size);
            src.close();

            for (BufferType dstType : TYPES) {
                Buffer dst = allocate(dstType, size);
                assertThrows(IllegalStateException.class, () -> dst.put(0, src, 0, 4),
                    dstType + " must refuse a closed " + srcType + " source");
                dst.close();
            }
        }
    }

    @Test
    void test_absolute_put_of_an_out_of_range_source_throws_index_out_of_bounds() {
        int size = 16;
        for (BufferType srcType : TYPES) {
            Buffer src = filled(srcType, size);
            for (BufferType dstType : TYPES) {
                Buffer dst = allocate(dstType, size);
                assertThrows(IndexOutOfBoundsException.class, () -> dst.put(0, src, size, 4),
                    dstType + " <- " + srcType + " srcIndex past the end");
                assertThrows(IndexOutOfBoundsException.class, () -> dst.put(0, src, size - 2, 4),
                    dstType + " <- " + srcType + " length past the end");
                dst.close();
            }
            src.close();
        }
    }
}
