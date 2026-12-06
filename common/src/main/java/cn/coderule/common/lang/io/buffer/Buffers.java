package cn.coderule.common.lang.io.buffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.ByteBuffer;
import java.util.Objects;

/**
 * The static factories of the buffer package, one entry for every way to create or wrap a
 * {@link Buffer}: {@link #allocate(int)} on the heap, {@link #allocateDirect(int)} off the heap,
 * {@link #allocate(BufferType, int)} for a type of the caller's choice, and the {@code wrap}
 * methods around storage that exists already.
 */
public final class Buffers {

    private Buffers() {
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
