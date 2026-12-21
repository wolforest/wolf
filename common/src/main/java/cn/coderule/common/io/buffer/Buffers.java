package cn.coderule.common.io.buffer;

import cn.coderule.common.io.buffer.impl.ByteBufBuffer;
import cn.coderule.common.io.buffer.impl.DirectByteBuffer;
import cn.coderule.common.io.buffer.impl.HeapByteBuffer;
import cn.coderule.common.io.buffer.impl.SegmentBuffer;
import cn.coderule.common.io.buffer.pool.DirectPool;
import cn.coderule.common.io.buffer.pool.SegmentPool;
import cn.coderule.common.io.buffer.pool.HeapPool;
import cn.coderule.common.io.buffer.pool.ByteBufPool;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * <p>The pools of the package are created here too: {@link #pool(BufferType, int, int)} for a
 * pool of every type, and {@link #pool(int, int)} for a pool of the off-heap cells behind
 * {@link #allocateDirect(int)}.
 *
 * <p>The static factories of the buffer package, one entry for every way to create or wrap a
 * {@link Buffer}: {@link #allocate(int)} on the heap, {@link #allocateDirect(int)} off the heap,
 * {@link #allocate(BufferType, int)} for a type of the caller's choice, and the {@code wrap}
 * methods around storage that exists already.
 */
public final class Buffers {

    private Buffers() {
    }

    /**
     * A pool of fixed size cells of the type, lending the cells out as buffers over the whole
     * life of the pool. The content of an acquired buffer is the residue of its previous use,
     * never zeroed, unless the pool was built with zeroOnRecycle.
     *
     * @param type     the storage of the cells
     * @param cells    how many cells the pool has. The pool of {@link BufferType#BYTEBUF} borrows
     *                 its memory from the pool of Netty instead: it never runs out, so this
     *                 number and grow do not apply there
     * @param cellSize the size of every cell, in bytes
     */
    public static BufferPool pool(BufferType type, int cells, int cellSize) {
        return pool(type, cells, cellSize, true, false);
    }

    /** the same, with the behavior past exhaustion and the hygiene of the pool chosen */
    public static BufferPool pool(BufferType type, int cells, int cellSize, boolean grow, boolean zeroOnRecycle) {
        Objects.requireNonNull(type, "type");
        return switch (type) {
            case ARRAY -> new HeapPool(cells, cellSize, grow, zeroOnRecycle);
            case BUFFER -> new DirectPool(cells, cellSize, grow, zeroOnRecycle);
            case SEGMENT -> new SegmentPool(cells, cellSize, grow, zeroOnRecycle);
            case BYTEBUF -> new ByteBufPool(cellSize, 0, true, zeroOnRecycle);
        };
    }

    /**
     * A pool of fixed size off-heap cells: a native segment pool where the runtime has the final
     * foreign memory API, else a pool of direct ByteBuffers — the storages behind
     * {@link #allocateDirect(int)}. The content of an acquired buffer is the residue of its
     * previous use, never zeroed, unless the pool was built with zeroOnRecycle.
     *
     * @param cells    how many cells the pool has
     * @param cellSize the size of every cell, in bytes
     */
    public static BufferPool pool(int cells, int cellSize) {
        return BufferType.SEGMENT.isSupported()
            ? pool(BufferType.SEGMENT, cells, cellSize)
            : pool(BufferType.BUFFER, cells, cellSize);
    }

    /** the same, with the behavior past exhaustion and the hygiene of the pool chosen */
    public static BufferPool pool(int cells, int cellSize, boolean grow, boolean zeroOnRecycle) {
        return BufferType.SEGMENT.isSupported()
            ? pool(BufferType.SEGMENT, cells, cellSize, grow, zeroOnRecycle)
            : pool(BufferType.BUFFER, cells, cellSize, grow, zeroOnRecycle);
    }


    /** creates zeroed heap storage of the size, and owns it */
    public static Buffer allocate(int capacity) {
        return HeapByteBuffer.allocate(checkCapacity(capacity));
    }

    /**
     * Creates zeroed storage of the type, and owns it.
     *
     * @throws UnsupportedOperationException if the type is not supported on this JDK
     */
    public static Buffer allocate(BufferType type, int capacity) {
        Objects.requireNonNull(type, "type");
        if (!type.isSupported()) {
            throw new UnsupportedOperationException(
                "type " + type + " is not supported on JDK " + Runtime.version().feature());
        }
        int size = checkCapacity(capacity);
        return switch (type) {
            case ARRAY -> HeapByteBuffer.allocate(size);
            case BUFFER -> DirectByteBuffer.allocate(size);
            case SEGMENT -> SegmentBuffer.allocate(size);
            case BYTEBUF -> ByteBufBuffer.allocate(size);
        };
    }

    /**
     * Creates zeroed off-heap storage, and owns it: a native segment where the runtime has the
     * final foreign memory API, else a direct ByteBuffer.
     */
    public static Buffer allocateDirect(int capacity) {
        return BufferType.SEGMENT.isSupported()
            ? SegmentBuffer.allocate(checkCapacity(capacity))
            : DirectByteBuffer.allocate(checkCapacity(capacity));
    }

    /** the whole array. The buffer does not own the array: closing it frees nothing */
    public static Buffer wrap(byte[] array) {
        return wrap(array, 0, array.length);
    }

    /**
     * length bytes of the array from offset. The buffer does not own the array: closing it frees
     * nothing.
     */
    public static Buffer wrap(byte[] array, int offset, int length) {
        return HeapByteBuffer.wrap(array, offset, length);
    }

    /**
     * What remains in the buffer, from its position to its limit; both are left as they are.
     * The buffer does not own the storage: closing it frees nothing, also for a direct buffer.
     */
    public static Buffer wrap(ByteBuffer buffer) {
        return buffer.hasArray()
            ? HeapByteBuffer.wrap(buffer)
            : DirectByteBuffer.wrap(buffer);
    }

    /**
     * What the ByteBuf holds, over its whole capacity. The buffer does not own the ByteBuf:
     * closing it frees nothing, not even its reference count. A composite ByteBuf is wrapped
     * as-is; only the single-ByteBuffer views (asByteBuffer and asSegment) are unavailable.
     */
    public static Buffer wrap(ByteBuf byteBuf) {
        return ByteBufBuffer.wrap(byteBuf);
    }

    /** checks the capacity of a factory call */
    private static int checkCapacity(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        return capacity;
    }
}
