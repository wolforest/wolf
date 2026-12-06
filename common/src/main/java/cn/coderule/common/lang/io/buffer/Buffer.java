package cn.coderule.common.lang.io.buffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.Closeable;
import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * A byte buffer with an interface modelled on {@link ByteBuffer}, over heap or off-heap storage.
 *
 * <p>Taken from ByteBuffer: position and limit with the relative accessors, the absolute
 * accessors, the bulk copies, the {@link #slice(int, int)} and {@link #asReadOnly()} views, the
 * byte order switch, and the property methods {@link #array()} with {@link #arrayOffset()},
 * {@link #isDirect()} and {@link #isReadOnly()}.
 *
 * <p>The absolute accessors take an index and touch no shared state: position, limit and byte
 * order belong to the instance, and the storage is only addressed absolutely. So the content can
 * be read from several threads, each one through its own instance, as long as nobody writes to it.
 * The relative accessors, and the methods that move the position or the limit, are not thread safe.
 *
 * <p>The instances are created by the static factories, one for every kind of storage:
 * <ul>
 *   <li>{@link #allocate(int)} on the heap, as a {@link HeapByteBuffer};</li>
 *   <li>{@link #allocateDirect(int)} off the heap: a {@link SegmentBuffer} where the runtime has
 *       the final foreign memory API, else a {@link DirectByteBuffer};</li>
 *   <li>{@link #allocate(BufferType, int)} for a type of the caller's choice;</li>
 *   <li>{@link #wrap(byte[])} and {@link #wrap(byte[], int, int)} around a byte array,
 *       {@link #wrap(ByteBuffer)} around what remains in a ByteBuffer, {@link #wrap(ByteBuf)}
 *       around what a Netty ByteBuf holds.</li>
 * </ul>
 *
 * <p>Where it differs from ByteBuffer:
 * <ul>
 *   <li>a buffer that created its storage owns it, and has to be closed. After close the buffer,
 *       and every view of it, is unusable; closing a view only closes that view. A buffer built
 *       around storage somebody else created, see the {@code wrap} methods, frees nothing — for a
 *       wrapped ByteBuf not even its reference count is touched;</li>
 *   <li>there is no content based equals, hashCode or compareTo: with a position the result would
 *       depend on state;</li>
 *   <li>{@link #array()} and {@link #arrayOffset()} are only for the heap storage of a
 *       {@link HeapByteBuffer}, even when a ByteBuf of another type happens to have an array.</li>
 * </ul>
 *
 * <p>Every implementation is self contained: it carries its storage, reaches it in the way that
 * suits it and shares nothing with the others.
 */
public interface Buffer extends Closeable {

    // ------------------------------------------------------------------------
    // create
    // ------------------------------------------------------------------------

    /** creates zeroed heap storage of the size, and owns it */
    static Buffer allocate(int capacity) {
        int size = checkCapacity(capacity);
        return new HeapByteBuffer(new byte[size], 0, size, false, true);
    }

    /**
     * Creates zeroed storage of the type, and owns it.
     *
     * @throws UnsupportedOperationException if the type is not supported on this JDK
     */
    static Buffer allocate(BufferType type, int capacity) {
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
    static Buffer allocateDirect(int capacity) {
        return BufferType.SEGMENT.isSupported()
            ? allocate(BufferType.SEGMENT, capacity)
            : allocate(BufferType.BUFFER, capacity);
    }

    /** the whole array. The buffer does not own the array: closing it frees nothing */
    static Buffer wrap(byte[] array) {
        return wrap(array, 0, array.length);
    }

    /**
     * length bytes of the array from offset. The buffer does not own the array: closing it frees
     * nothing.
     */
    static Buffer wrap(byte[] array, int offset, int length) {
        Objects.requireNonNull(array, "array");
        Objects.checkFromIndexSize(offset, length, array.length);
        return new HeapByteBuffer(array, offset, length, false, false);
    }

    /**
     * What remains in the buffer, from its position to its limit; both are left as they are.
     * The buffer does not own the storage: closing it frees nothing, also for a direct buffer.
     */
    static Buffer wrap(ByteBuffer buffer) {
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
    static Buffer wrap(ByteBuf byteBuf) {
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

    // ------------------------------------------------------------------------
    // properties
    // ------------------------------------------------------------------------

    BufferType type();

    int capacity();

    /** true when the content lives outside the heap */
    boolean isDirect();

    boolean isReadOnly();

    /**
     * @return false for a read-only buffer backed by an array, and for every type but ARRAY, as
     *         in ByteBuffer
     */
    boolean hasArray();

    /**
     * @return the whole backing array; the content of this buffer starts at {@link #arrayOffset()}
     * @throws ReadOnlyBufferException if the buffer is read-only and backed by an array
     * @throws UnsupportedOperationException unless the type is {@link BufferType#ARRAY}
     */
    byte[] array();

    /**
     * @return the offset within {@link #array()} at which the content of this buffer starts
     * @throws ReadOnlyBufferException if the buffer is read-only and backed by an array
     * @throws UnsupportedOperationException unless the type is {@link BufferType#ARRAY}
     */
    int arrayOffset();

    // ------------------------------------------------------------------------
    // position and limit
    // ------------------------------------------------------------------------

    int position();

    /**
     * @throws IllegalArgumentException if the new position is negative or beyond the limit
     */
    Buffer position(int newPosition);

    int limit();

    /**
     * The position is moved back to the new limit if it is beyond it.
     *
     * @throws IllegalArgumentException if the new limit is negative or beyond the capacity
     */
    Buffer limit(int newLimit);

    /** the bytes from the position to the limit */
    int remaining();

    boolean hasRemaining();

    /** position 0, limit the capacity; nothing is written */
    Buffer clear();

    /** limit the position, position 0: what was written is what remains */
    Buffer flip();

    /** position 0: what remains can be read again */
    Buffer rewind();

    // ------------------------------------------------------------------------
    // relative accessors
    // ------------------------------------------------------------------------

    byte get();

    Buffer put(byte value);

    char getChar();

    Buffer putChar(char value);

    short getShort();

    Buffer putShort(short value);

    int getInt();

    Buffer putInt(int value);

    long getLong();

    Buffer putLong(long value);

    float getFloat();

    Buffer putFloat(float value);

    double getDouble();

    Buffer putDouble(double value);

    Buffer get(byte[] dst);

    /**
     * @param dstOffset the offset within dst at which the first byte is written
     */
    Buffer get(byte[] dst, int dstOffset, int length);

    /**
     * Copies what fits in dst, that is its remaining bytes. The positions of both buffers move
     * past the copy.
     */
    Buffer get(ByteBuffer dst);

    Buffer put(byte[] src);

    /**
     * @param srcOffset the offset within src at which the first byte is read
     */
    Buffer put(byte[] src, int srcOffset, int length);

    /**
     * Copies what remains in src. The positions of both buffers move past the copy.
     */
    Buffer put(ByteBuffer src);

    /**
     * Copies what remains in src. The positions of both buffers move past the copy.
     *
     * @throws IllegalArgumentException if src is this buffer
     */
    Buffer put(Buffer src);

    // ------------------------------------------------------------------------
    // absolute accessors: the relative ones with an index
    // ------------------------------------------------------------------------

    byte get(int index);

    Buffer put(int index, byte value);

    char getChar(int index);

    Buffer putChar(int index, char value);

    short getShort(int index);

    Buffer putShort(int index, short value);

    int getInt(int index);

    Buffer putInt(int index, int value);

    long getLong(int index);

    Buffer putLong(int index, long value);

    float getFloat(int index);

    Buffer putFloat(int index, float value);

    double getDouble(int index);

    Buffer putDouble(int index, double value);

    Buffer get(int index, byte[] dst);

    /**
     * @param dstOffset the offset within dst at which the first byte is written
     */
    Buffer get(int index, byte[] dst, int dstOffset, int length);

    /**
     * Copies what fits in dst, that is its remaining bytes. The positions of both buffers are
     * unchanged.
     */
    Buffer get(int index, ByteBuffer dst);

    /**
     * @param dstIndex the index within dst at which the first byte is written, counted from the
     *                 start of dst and not from its position, as in ByteBuffer
     */
    Buffer get(int index, ByteBuffer dst, int dstIndex, int length);

    Buffer put(int index, byte[] src);

    /**
     * @param srcOffset the offset within src at which the first byte is read
     */
    Buffer put(int index, byte[] src, int srcOffset, int length);

    /**
     * Copies what remains in src, from its position to its limit. The positions of both
     * buffers are unchanged.
     */
    Buffer put(int index, ByteBuffer src);

    /**
     * @param srcIndex the index within src at which the first byte is read, counted from the
     *                 start of src and not from its position, as in ByteBuffer
     */
    Buffer put(int index, ByteBuffer src, int srcIndex, int length);

    /**
     * Copies what remains in src, from its position to its limit. The positions of both
     * buffers are unchanged.
     */
    Buffer put(int index, Buffer src);

    /**
     * @param srcIndex the index within src at which the first byte is read, counted from the
     *                 start of src and not from its position, as in ByteBuffer
     */
    Buffer put(int index, Buffer src, int srcIndex, int length);

    // ------------------------------------------------------------------------
    // views
    // ------------------------------------------------------------------------

    /**
     * @return a buffer that shares the storage of this one and holds the bytes that remain, from
     *         the position to the limit. It does not own the storage: closing it frees nothing,
     *         and it becomes unusable when the owner of the storage closes it
     */
    Buffer slice();

    /**
     * @return a buffer that shares the storage of this one from index for length bytes. It does
     *         not own the storage: closing it frees nothing, and it becomes unusable when the
     *         owner of the storage closes it. It is read-only if this buffer is
     */
    Buffer slice(int index, int length);

    /**
     * @return a buffer over the same bytes, with the byte order and the read-only flag of this
     *         one, and a position and limit of its own
     */
    Buffer duplicate();

    /**
     * @return a read-only view of this buffer that shares the storage, the byte order, the
     *         position and the limit
     */
    Buffer asReadOnly();

    /**
     * @return a view of the content of this buffer: position 0, limit {@link #capacity()}, heap or
     *         direct like the storage, in the byte order of this buffer, read-only if this buffer
     *         is. It becomes unusable when the owner of the storage closes it
     */
    ByteBuffer asByteBuffer();

    /**
     * @return a view of the content of this buffer, read-only if this buffer is. It becomes
     *         unusable when the owner of the storage closes it
     */
    MemorySegment asSegment();

    // ------------------------------------------------------------------------
    // copy
    // ------------------------------------------------------------------------

    /**
     * @return a new, writable buffer that owns storage of the same type and holds a copy of the
     *         bytes that remain, from the position to the limit
     */
    Buffer copy();

    /**
     * @return a new, writable buffer that owns storage of the same type and holds a copy of
     *         length bytes from index
     */
    Buffer copy(int index, int length);

    /** @return a copy of the bytes that remain, from the position to the limit */
    byte[] toArray();

    // ------------------------------------------------------------------------
    // order
    // ------------------------------------------------------------------------

    ByteOrder order();

    /** the byte order of multi-byte values, in this buffer only */
    Buffer order(ByteOrder order);

    // ------------------------------------------------------------------------
    // misc
    // ------------------------------------------------------------------------

    /**
     * Moves the bytes that remain to the start of the buffer. The position is then the length
     * of what was moved, the limit is the capacity.
     */
    Buffer compact();

    /**
     * Writes 0 into every byte of the buffer, over the whole capacity. The position and the limit
     * do not move. For a buffer of a {@link BufferPool} this is how the residue of the previous
     * use is cleaned up, before or after the work with the buffer.
     *
     * @throws ReadOnlyBufferException if the buffer is read-only
     */
    Buffer zero();

    /**
     * Releases the storage when the buffer owns it, and makes the buffer unusable. Idempotent.
     * The views of this buffer become unusable as well; closing a view only closes that view.
     * A direct ByteBuffer is released only when the runtime allows it, otherwise the JVM frees it
     * with its Cleaner once it is unreachable.
     */
    @Override
    void close();
}
