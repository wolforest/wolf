package cn.coderule.common.lang.io.buffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * <p>The pools of the package are created here too: {@link #pool(BufferType, int, int)} for a
 * pool of every type, and {@link #pool(int, int)} for a pool of the off-heap cells behind
 * {@link #allocateDirect(int)}.
 *
 * The static factories of the buffer package, one entry for every way to create or wrap a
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
        int size = checkCapacity(capacity);
        return new HeapByteBuffer(new byte[size], 0, size, false, true);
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
            case ARRAY -> new HeapByteBuffer(new byte[size], 0, size, false, true);
            case BUFFER -> new DirectByteBuffer(ByteBuffer.allocateDirect(size), 0, size, false, true);
            case SEGMENT -> SegmentBuffer.allocate(size);
            case BYTEBUF -> new ByteBufBuffer(Unpooled.directBuffer(size), 0, size, false, true);
        };
    }

    /**
     * Creates zeroed off-heap storage, and owns it: a native segment where the runtime has the
     * final foreign memory API, else a direct ByteBuffer.
     */
    public static Buffer allocateDirect(int capacity) {
        return BufferType.SEGMENT.isSupported()
            ? allocate(BufferType.SEGMENT, capacity)
            : allocate(BufferType.BUFFER, capacity);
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
        Objects.requireNonNull(array, "array");
        Objects.checkFromIndexSize(offset, length, array.length);
        return new HeapByteBuffer(array, offset, length, false, false);
    }

    /**
     * What remains in the buffer, from its position to its limit; both are left as they are.
     * The buffer does not own the storage: closing it frees nothing, also for a direct buffer.
     */
    public static Buffer wrap(ByteBuffer buffer) {
        Objects.requireNonNull(buffer, "buffer");
        boolean readOnly = buffer.isReadOnly();
        int length = buffer.remaining();
        if (buffer.hasArray()) {
            int offset = buffer.arrayOffset() + buffer.position();
            return new HeapByteBuffer(buffer.array(), offset, length, false, false);
        }
        return new DirectByteBuffer(buffer, 0, length, readOnly, false);
    }

    /**
     * What the ByteBuf holds, over its whole capacity. The buffer does not own the ByteBuf:
     * closing it frees nothing, not even its reference count. A composite ByteBuf is refused.
     */
    public static Buffer wrap(ByteBuf byteBuf) {
        Objects.requireNonNull(byteBuf, "byteBuf");
        return new ByteBufBuffer(byteBuf, 0, byteBuf.capacity(), false, false);
    }

    /** checks the capacity of a factory call */
    private static int checkCapacity(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        return capacity;
    }
}
