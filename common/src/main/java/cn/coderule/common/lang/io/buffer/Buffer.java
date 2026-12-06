package cn.coderule.common.lang.io.buffer;

import java.io.Closeable;
import java.lang.foreign.MemorySegment;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * A byte buffer with an interface modeled on {@link ByteBuffer}, over heap or off-heap storage.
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
 * <p>Where it differs from ByteBuffer:
 * <ul>
 *   <li>one class covers every kind of storage. {@link #of(BufferType, int)} takes a type and a
 *       size, and the object creates the storage itself: {@link BufferType#ARRAY} is a heap byte[],
 *       {@link BufferType#BUFFER} a direct ByteBuffer, {@link BufferType#SEGMENT} a native
 *       MemorySegment kept alive by an arena. {@link #allocate(int)} and
 *       {@link #allocateDirect(int)} pick the type;</li>
 *   <li>a buffer that created its storage owns it, and has to be closed. After close the buffer,
 *       and every view of it, is unusable; closing a view only closes that view. A buffer built
 *       around storage somebody else created, see the {@code wrap} methods, frees nothing;</li>
 *   <li>there is no content based equals, hashCode or compareTo: with a position the result would
 *       depend on state.</li>
 * </ul>
 */
public final class Buffer implements Closeable {

    private final BufferType type;
    /** shared with every view of this storage */
    private final Storage storage;
    /** where the content of this buffer starts inside the storage */
    private final int offset;
    private final int capacity;
    private final boolean readOnly;
    /** true only for the buffer that created the storage; views share it and never release it */
    private final boolean owner;
    /** the owner is the only one that releases the storage, so this flag is per buffer */
    private volatile boolean closed;

    /** the whole storage, addressed only absolutely; one per buffer, so that the byte order is its own */
    private final ByteBuffer view;
    private ByteOrder order;
    private int position;
    private int limit;

    /** a buffer over storage that exists already */
    Buffer(BufferType type, Storage storage, int offset, int capacity, boolean readOnly, boolean owner) {
        this.type = type;
        this.storage = storage;
        this.offset = offset;
        this.capacity = capacity;
        this.readOnly = readOnly;
        this.owner = owner;
        this.view = storage.view.duplicate();
        this.order = ByteOrder.BIG_ENDIAN;
        this.limit = capacity;
    }

    /** creates zeroed storage of the given type and size, and owns it */
    public static Buffer of(BufferType type, int capacity) {
        Objects.requireNonNull(type, "type");
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        if (!type.isSupported()) {
            throw new UnsupportedOperationException(
                "type " + type + " is not supported on JDK " + Runtime.version().feature());
        }
        return new Buffer(type, newStorage(type, capacity), 0, capacity, false, true);
    }

    /** creates zeroed heap storage, and owns it */
    public static Buffer allocate(int capacity) {
        return of(BufferType.ARRAY, capacity);
    }

    /**
     * Creates zeroed off-heap storage, and owns it: a native segment where the runtime has the
     * final foreign memory API, else a direct ByteBuffer.
     */
    public static Buffer allocateDirect(int capacity) {
        return of(BufferType.SEGMENT.isSupported() ? BufferType.SEGMENT : BufferType.BUFFER, capacity);
    }

    /** the whole array. The buffer does not own the array: closing it frees nothing */
    public static Buffer wrap(byte[] array) {
        Objects.requireNonNull(array, "array");
        return new Buffer(BufferType.ARRAY, new ArrayStorage(array), 0, array.length, false, false);
    }

    /**
     * length bytes of the array from offset. The buffer does not own the array: closing it frees
     * nothing.
     */
    public static Buffer wrap(byte[] array, int offset, int length) {
        Objects.requireNonNull(array, "array");
        Objects.checkFromIndexSize(offset, length, array.length);
        return new Buffer(BufferType.ARRAY, new ArrayStorage(array), offset, length, false, false);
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
            return new Buffer(BufferType.ARRAY, new ArrayStorage(buffer.array()), offset, length, false, false);
        }
        return new Buffer(BufferType.BUFFER, new BufferStorage(buffer), 0, length, readOnly, false);
    }

    // ---- properties ----

    public BufferType type() {
        return type;
    }

    public int capacity() {
        ensureOpen();
        return capacity;
    }

    /**
     * @return true when the content lives outside the heap (types BUFFER and SEGMENT)
     */
    public boolean isDirect() {
        return storage.isDirect();
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    /**
     * @return false for a read-only buffer backed by an array, as in ByteBuffer
     */
    public boolean hasArray() {
        return type == BufferType.ARRAY && !readOnly;
    }

    /**
     * @return the whole backing array; the content of this buffer starts at {@link #arrayOffset()}
     * @throws ReadOnlyBufferException if the buffer is read-only and backed by an array
     * @throws UnsupportedOperationException unless the type is {@link BufferType#ARRAY}
     */
    public byte[] array() {
        ensureOpen();
        if (type != BufferType.ARRAY) {
            throw new UnsupportedOperationException("type " + type + " is not backed by an accessible array");
        }
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
        return ((ArrayStorage) storage).array();
    }

    /**
     * @return the offset within {@link #array()} at which the content of this buffer starts
     * @throws ReadOnlyBufferException if the buffer is read-only and backed by an array
     * @throws UnsupportedOperationException unless the type is {@link BufferType#ARRAY}
     */
    public int arrayOffset() {
        ensureOpen();
        if (type != BufferType.ARRAY) {
            throw new UnsupportedOperationException("type " + type + " is not backed by an accessible array");
        }
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
        return offset;
    }

    // ---- position and limit ----

    public int position() {
        ensureOpen();
        return position;
    }

    /**
     * @throws IllegalArgumentException if the new position is negative or beyond the limit
     */
    public Buffer position(int newPosition) {
        ensureOpen();
        if (newPosition < 0 || newPosition > limit) {
            throw new IllegalArgumentException("position " + newPosition + " is out of range");
        }
        position = newPosition;
        return this;
    }

    public int limit() {
        ensureOpen();
        return limit;
    }

    /**
     * The position is moved back to the new limit if it is beyond it.
     *
     * @throws IllegalArgumentException if the new limit is negative or beyond the capacity
     */
    public Buffer limit(int newLimit) {
        ensureOpen();
        if (newLimit < 0 || newLimit > capacity) {
            throw new IllegalArgumentException("limit " + newLimit + " is out of range");
        }
        limit = newLimit;
        if (position > limit) {
            position = limit;
        }
        return this;
    }

    /** the bytes from the position to the limit */
    public int remaining() {
        ensureOpen();
        return limit - position;
    }

    public boolean hasRemaining() {
        ensureOpen();
        return position < limit;
    }

    /** position 0, limit the capacity; nothing is written */
    public Buffer clear() {
        ensureOpen();
        position = 0;
        limit = capacity;
        return this;
    }

    /** limit the position, position 0: what was written is what remains */
    public Buffer flip() {
        ensureOpen();
        limit = position;
        position = 0;
        return this;
    }

    /** position 0: what remains can be read again */
    public Buffer rewind() {
        ensureOpen();
        position = 0;
        return this;
    }

    // ---- relative accessors ----

    public byte get() {
        int index = next(1);
        return view.get(offset + index);
    }

    public Buffer put(byte value) {
        int index = nextWritable(1);
        view.put(offset + index, value);
        return this;
    }

    public char getChar() {
        int index = next(2);
        return view.getChar(offset + index);
    }

    public Buffer putChar(char value) {
        int index = nextWritable(2);
        view.putChar(offset + index, value);
        return this;
    }

    public short getShort() {
        int index = next(2);
        return view.getShort(offset + index);
    }

    public Buffer putShort(short value) {
        int index = nextWritable(2);
        view.putShort(offset + index, value);
        return this;
    }

    public int getInt() {
        int index = next(4);
        return view.getInt(offset + index);
    }

    public Buffer putInt(int value) {
        int index = nextWritable(4);
        view.putInt(offset + index, value);
        return this;
    }

    public long getLong() {
        int index = next(8);
        return view.getLong(offset + index);
    }

    public Buffer putLong(long value) {
        int index = nextWritable(8);
        view.putLong(offset + index, value);
        return this;
    }

    public float getFloat() {
        int index = next(4);
        return view.getFloat(offset + index);
    }

    public Buffer putFloat(float value) {
        int index = nextWritable(4);
        view.putFloat(offset + index, value);
        return this;
    }

    public double getDouble() {
        int index = next(8);
        return view.getDouble(offset + index);
    }

    public Buffer putDouble(double value) {
        int index = nextWritable(8);
        view.putDouble(offset + index, value);
        return this;
    }

    public Buffer get(byte[] dst) {
        return get(dst, 0, dst.length);
    }

    /**
     * @param dstOffset the offset within dst at which the first byte is written
     */
    public Buffer get(byte[] dst, int dstOffset, int length) {
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        view.get(offset + next(length), dst, dstOffset, length);
        return this;
    }

    /**
     * Copies what fits in dst, that is its remaining bytes. The positions of both buffers move
     * past the copy.
     */
    public Buffer get(ByteBuffer dst) {
        Objects.requireNonNull(dst, "dst");
        int length = dst.remaining();
        ensureOpen();
        if (length > limit - position) {
            throw new BufferUnderflowException();
        }
        read(position, dst, dst.position(), length);
        position += length;
        dst.position(dst.position() + length);
        return this;
    }

    public Buffer put(byte[] src) {
        return put(src, 0, src.length);
    }

    /**
     * @param srcOffset the offset within src at which the first byte is read
     */
    public Buffer put(byte[] src, int srcOffset, int length) {
        Objects.checkFromIndexSize(srcOffset, length, src.length);
        view.put(offset + nextWritable(length), src, srcOffset, length);
        return this;
    }

    /**
     * Copies what remains in src. The positions of both buffers move past the copy.
     */
    public Buffer put(ByteBuffer src) {
        Objects.requireNonNull(src, "src");
        int length = src.remaining();
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        view.put(offset + position, src, src.position(), length);
        position += length;
        src.position(src.position() + length);
        return this;
    }

    /**
     * Copies what remains in src. The positions of both buffers move past the copy.
     *
     * @throws IllegalArgumentException if src is this buffer
     */
    public Buffer put(Buffer src) {
        Objects.requireNonNull(src, "src");
        if (src == this) {
            throw new IllegalArgumentException("a buffer can not be copied into itself");
        }
        int length = src.remaining();
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        view.put(offset + position, src.view, src.offset + src.position, length);
        position += length;
        src.position += length;
        return this;
    }

    // ---- absolute accessors: the ones above with an index ----

    public byte get(int index) {
        ensureOpen();
        checkIndex(index, 1);
        return view.get(offset + index);
    }

    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        view.put(offset + index, value);
        return this;
    }

    public char getChar(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return view.getChar(offset + index);
    }

    public Buffer putChar(int index, char value) {
        ensureWritable();
        checkIndex(index, 2);
        view.putChar(offset + index, value);
        return this;
    }

    public short getShort(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return view.getShort(offset + index);
    }

    public Buffer putShort(int index, short value) {
        ensureWritable();
        checkIndex(index, 2);
        view.putShort(offset + index, value);
        return this;
    }

    public int getInt(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return view.getInt(offset + index);
    }

    public Buffer putInt(int index, int value) {
        ensureWritable();
        checkIndex(index, 4);
        view.putInt(offset + index, value);
        return this;
    }

    public long getLong(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return view.getLong(offset + index);
    }

    public Buffer putLong(int index, long value) {
        ensureWritable();
        checkIndex(index, 8);
        view.putLong(offset + index, value);
        return this;
    }

    public float getFloat(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return view.getFloat(offset + index);
    }

    public Buffer putFloat(int index, float value) {
        ensureWritable();
        checkIndex(index, 4);
        view.putFloat(offset + index, value);
        return this;
    }

    public double getDouble(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return view.getDouble(offset + index);
    }

    public Buffer putDouble(int index, double value) {
        ensureWritable();
        checkIndex(index, 8);
        view.putDouble(offset + index, value);
        return this;
    }

    public Buffer get(int index, byte[] dst) {
        return get(index, dst, 0, dst.length);
    }

    /**
     * @param dstOffset the offset within dst at which the first byte is written
     */
    public Buffer get(int index, byte[] dst, int dstOffset, int length) {
        ensureOpen();
        checkIndex(index, length);
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        view.get(offset + index, dst, dstOffset, length);
        return this;
    }

    /**
     * Copies what fits in dst, that is its remaining bytes. The positions of both buffers are
     * unchanged.
     */
    public Buffer get(int index, ByteBuffer dst) {
        Objects.requireNonNull(dst, "dst");
        return get(index, dst, dst.position(), dst.remaining());
    }

    /**
     * @param dstIndex the index within dst at which the first byte is written, counted from the
     *                 start of dst and not from its position, as in ByteBuffer
     */
    public Buffer get(int index, ByteBuffer dst, int dstIndex, int length) {
        ensureOpen();
        checkIndex(index, length);
        Objects.checkFromIndexSize(dstIndex, length, dst.limit());
        read(index, dst, dstIndex, length);
        return this;
    }

    public Buffer put(int index, byte[] src) {
        return put(index, src, 0, src.length);
    }

    /**
     * @param srcOffset the offset within src at which the first byte is read
     */
    public Buffer put(int index, byte[] src, int srcOffset, int length) {
        ensureWritable();
        checkIndex(index, length);
        Objects.checkFromIndexSize(srcOffset, length, src.length);
        view.put(offset + index, src, srcOffset, length);
        return this;
    }

    /**
     * Copies what remains in src, from its position to its limit. The positions of both
     * buffers are unchanged.
     */
    public Buffer put(int index, ByteBuffer src) {
        return put(index, src, src.position(), src.remaining());
    }

    /**
     * @param srcIndex the index within src at which the first byte is read, counted from the
     *                 start of src and not from its position, as in ByteBuffer
     */
    public Buffer put(int index, ByteBuffer src, int srcIndex, int length) {
        ensureWritable();
        checkIndex(index, length);
        Objects.checkFromIndexSize(srcIndex, length, src.limit());
        view.put(offset + index, src, srcIndex, length);
        return this;
    }

    /**
     * Copies what remains in src, from its position to its limit. The positions of both
     * buffers are unchanged.
     */
    public Buffer put(int index, Buffer src) {
        Objects.requireNonNull(src, "src");
        return put(index, src, src.position(), src.remaining());
    }

    /**
     * @param srcIndex the index within src at which the first byte is read, counted from the
     *                 start of src and not from its position, as in ByteBuffer
     */
    public Buffer put(int index, Buffer src, int srcIndex, int length) {
        ensureWritable();
        checkIndex(index, length);
        src.ensureOpen();
        src.checkIndex(srcIndex, length);
        view.put(offset + index, src.view, src.offset + srcIndex, length);
        return this;
    }

    // ---- views ----

    /**
     * @return a buffer that shares the storage of this one and holds the bytes that remain, from
     *         the position to the limit. It does not own the storage: closing it frees nothing,
     *         and it becomes unusable when this buffer is closed as the owner
     */
    public Buffer slice() {
        return slice(position(), remaining());
    }

    /**
     * @return a buffer that shares the storage of this one from index for length bytes. It does
     *         not own the storage: closing it frees nothing, and it becomes unusable when this
     *         buffer is closed as the owner. It is read-only if this buffer is
     */
    public Buffer slice(int index, int length) {
        ensureOpen();
        checkIndex(index, length);
        return newView(index, length, readOnly);
    }

    /**
     * @return a buffer over the same bytes, with the byte order and the read-only flag of this
     *         one, and a position and limit of its own
     */
    public Buffer duplicate() {
        ensureOpen();
        Buffer duplicate = newView(0, capacity, readOnly);
        duplicate.position = position;
        duplicate.limit = limit;
        return duplicate;
    }

    /**
     * @return a read-only view of this buffer that shares the storage, the byte order, the
     *         position and the limit
     */
    public Buffer asReadOnly() {
        ensureOpen();
        if (readOnly) {
            return this;
        }
        Buffer view = newView(0, capacity, true);
        view.position = position;
        view.limit = limit;
        return view;
    }

    /**
     * @return a view of the content of this buffer: position 0, limit {@link #capacity()}, heap or
     *         direct like the storage, in the byte order of this buffer, read-only if this buffer
     *         is. It becomes unusable when this buffer is closed as the owner
     */
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer view = this.view.duplicate();
        view.position(offset).limit(offset + capacity);
        ByteBuffer slice = readOnly ? view.asReadOnlyBuffer().slice() : view.slice();
        // a derived ByteBuffer is always big-endian
        return slice.order(order);
    }

    /**
     * @return a view of the content of this buffer, read-only if this buffer is. It becomes
     *         unusable when this buffer is closed as the owner
     */
    public MemorySegment asSegment() {
        ensureOpen();
        MemorySegment segment = storage.segment().asSlice(offset, capacity);
        return readOnly ? segment.asReadOnly() : segment;
    }

    // ---- copy ----

    /**
     * @return a new, writable buffer that owns storage of the same type and holds a copy of the
     *         bytes that remain, from the position to the limit
     */
    public Buffer copy() {
        return copy(position(), remaining());
    }

    /**
     * @return a new, writable buffer that owns storage of the same type and holds a copy of
     *         length bytes from index
     */
    public Buffer copy(int index, int length) {
        ensureOpen();
        checkIndex(index, length);
        Buffer copy = new Buffer(type, newStorage(type, length), 0, length, false, true);
        copy.order(order);
        copy.view.put(0, view, offset + index, length);
        return copy;
    }

    /**
     * @return a copy of the bytes that remain, from the position to the limit
     */
    public byte[] toArray() {
        ensureOpen();
        byte[] array = new byte[limit - position];
        view.get(offset + position, array, 0, array.length);
        return array;
    }

    // ---- order ----

    public ByteOrder order() {
        return order;
    }

    /** the byte order of multibyte values, in this buffer only */
    public Buffer order(ByteOrder order) {
        ensureOpen();
        this.order = Objects.requireNonNull(order, "order");
        view.order(this.order);
        return this;
    }

    // ---- misc ----

    /**
     * Moves the bytes that remain to the start of the buffer. The position is then the length
     * of what was moved, the limit is the capacity.
     */
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            view.put(offset, view, offset + position, length);
        }
        position = length;
        limit = capacity;
        return this;
    }

    /**
     * Releases the storage when the buffer owns it, and makes the buffer unusable. Idempotent.
     * The views of this buffer become unusable as well; closing a view only closes that view.
     * A direct ByteBuffer is released only when the runtime allows it, otherwise the JVM frees it
     * with its Cleaner once it is unreachable.
     */
    @Override
    public void close() {
        if (!closed) {
            closed = true;
            if (owner) {
                storage.release();
            }
        }
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type + ", offset=" + offset + ", capacity=" + capacity
            + ", position=" + position + ", limit=" + limit
            + (readOnly ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    /** copies length bytes of this buffer from index into dst at dstIndex; the ranges are checked by the caller */
    private void read(int index, ByteBuffer dst, int dstIndex, int length) {
        // ByteBuffer has no absolute bulk get, so both sides are addressed through a duplicate
        ByteBuffer source = view.duplicate();
        source.limit(offset + index + length).position(offset + index);
        ByteBuffer target = dst.duplicate();
        target.limit(dstIndex + length).position(dstIndex);
        target.put(source);
    }

    /** a buffer that shares the storage of this one; it owns nothing, so closing it frees nothing */
    private Buffer newView(int index, int length, boolean readOnly) {
        Buffer view = new Buffer(type, storage, offset + index, length, readOnly, false);
        // the byte order of a buffer is its own, nothing carries it over
        view.order(order);
        return view;
    }

    /** zeroed storage of the type, whether the type is offered on this JDK or not */
    static Storage newStorage(BufferType type, int size) {
        return switch (type) {
            case ARRAY -> new ArrayStorage(new byte[size]);
            case BUFFER -> new BufferStorage(ByteBuffer.allocateDirect(size));
            case SEGMENT -> SegmentStorage.ofSize(size);
        };
    }

    /** the index to read length bytes from; the position moves past them */
    private int next(int length) {
        ensureOpen();
        if (length > limit - position) {
            throw new BufferUnderflowException();
        }
        int index = position;
        position = index + length;
        return index;
    }

    /** the index to write length bytes to; the position moves past them */
    private int nextWritable(int length) {
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        int index = position;
        position = index + length;
        return index;
    }

    private void ensureOpen() {
        if (closed || storage.isReleased()) {
            throw new IllegalStateException("Buffer is closed");
        }
    }

    private void ensureWritable() {
        ensureOpen();
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
    }

    private void checkIndex(int index, int bytes) {
        // bytes < 0 is checked on its own: it would pass the second test, as capacity - index is positive
        if (index < 0 || bytes < 0 || bytes > capacity - index) {
            throw new IndexOutOfBoundsException(
                "index " + index + ", " + bytes + " bytes, capacity " + capacity);
        }
    }
}
