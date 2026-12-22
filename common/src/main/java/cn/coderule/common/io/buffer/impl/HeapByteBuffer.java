package cn.coderule.common.io.buffer.impl;

import cn.coderule.common.io.buffer.Buffer;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.BufferType;
import java.lang.foreign.MemorySegment;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * plan-2 standalone implementation: a heap byte array carries the content through a ByteBuffer
 * over it, so that the window, the byte order and the read-only state are the ByteBuffer's own.
 *
 * <p>The buffer is a window of the array: position 0 is the first byte of the window, the limit
 * is its end, and a view is a slice of the window. {@link #array()} and {@link #arrayOffset()}
 * still hand out the whole backing array and the start of the window in it.
 */
public final class HeapByteBuffer implements Buffer {

    /** CAS handle of the closed flag: the close protocol without a monitor */
    private static final VarHandle CLOSED;

    static {
        try {
            CLOSED = MethodHandles.lookup().findVarHandle(HeapByteBuffer.class, "closed", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** the heap window of this buffer: the access channel and the source of the properties */
    final ByteBuffer bb;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    final BufferPool pool;
    /**
     * the buffer that controls the lifetime of the storage: this buffer when it owns the storage
     * or was lent by a pool, the controller when it is a view, null when the storage is foreign.
     */
    private final HeapByteBuffer root;
    private volatile boolean closed;
    private int position;
    private int limit;

    /** storage of the caller: foreign, or lent by a pool */
    HeapByteBuffer(ByteBuffer buffer, BufferPool pool) {
        // the pooled wrapper controls the lifetime of the storage, so it points root at itself;
        // a buffer over foreign storage points it nowhere.
        this.root = pool != null ? this : null;
        // bb is the window of this buffer: position 0 is the first byte of the window, the limit
        // is its end, and every access is absolute. The pooled wrapper keeps the buffer as-is, so
        // that its array is the cell it returns to the pool; a buffer over foreign storage slices
        // it, which makes the window start at the current position of the caller buffer and keeps
        // its read-only state.
        this.bb = root == this ? buffer : buffer.slice();
        this.bb.order(ByteOrder.BIG_ENDIAN);
        this.pool = pool;
        this.limit = this.bb.capacity();
    }

    /** a buffer over the whole array it owns: closing it frees nothing, the heap is left to the GC */
    private HeapByteBuffer(ByteBuffer owned) {
        this.root = this;
        this.bb = owned;
        this.bb.order(ByteOrder.BIG_ENDIAN);
        this.pool = null;
        this.limit = this.bb.capacity();
    }

    /** a view over a slice of a source buffer; created through {@link #newView} */
    private HeapByteBuffer(ByteBuffer view, HeapByteBuffer root, BufferPool pool) {
        this.bb = view;
        this.pool = pool;
        this.root = root;
        this.limit = view.capacity();
    }

    /**
     * Creates a view of this buffer: the slice is the window of the view, so that its indexes
     * start at zero, and it inherits the byte order and the read-only state of this buffer. A
     * view never owns the storage; it watches {@code root} so that access after the storage
     * closed fails instead of reaching the array of somebody else.
     */
    private HeapByteBuffer newView(int index, int length, BufferPool pool) {
        return new HeapByteBuffer(
            bb.slice(index, length).order(order()), root, pool);
    }

    /** creates zeroed heap storage of the size, and owns it */
    public static Buffer allocate(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        return new HeapByteBuffer(ByteBuffer.wrap(new byte[capacity]));
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell. For the pool implementations */
    public static Buffer pooled(byte[] cell, BufferPool pool) {
        return new HeapByteBuffer(ByteBuffer.wrap(cell), pool);
    }

    /**
     * length bytes of the array from offset. The buffer does not own the array: closing it frees
     * nothing.
     */
    public static Buffer wrap(byte[] array, int offset, int length) {
        Objects.requireNonNull(array, "array");
        Objects.checkFromIndexSize(offset, length, array.length);
        return new HeapByteBuffer(ByteBuffer.wrap(array, offset, length), null);
    }

    /**
     * The heap content of the buffer, from its position to its limit. Only for a buffer with an
     * array, see {@code hasArray}.
     */
    public static Buffer wrap(ByteBuffer buffer) {
        Objects.requireNonNull(buffer, "buffer");
        return new HeapByteBuffer(buffer, null);
    }

    @Override
    public BufferType type() {
        return BufferType.ARRAY;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return bb.capacity();
    }

    @Override
    public boolean isDirect() {
        return false;
    }

    @Override
    public boolean isReadOnly() {
        return bb.isReadOnly();
    }

    @Override
    public boolean hasArray() {
        return bb.hasArray();
    }

    @Override
    public byte[] array() {
        ensureOpen();
        if (!bb.hasArray()) {
            throw new ReadOnlyBufferException();
        }
        return bb.array();
    }

    @Override
    public int arrayOffset() {
        ensureOpen();
        if (!bb.hasArray()) {
            throw new ReadOnlyBufferException();
        }
        return bb.arrayOffset();
    }

    @Override
    public int position() {
        ensureOpen();
        return position;
    }

    @Override
    public Buffer position(int newPosition) {
        ensureOpen();
        if (newPosition < 0 || newPosition > limit) {
            throw new IllegalArgumentException("position " + newPosition + " is out of range");
        }
        position = newPosition;
        return this;
    }

    @Override
    public int limit() {
        ensureOpen();
        return limit;
    }

    @Override
    public Buffer limit(int newLimit) {
        ensureOpen();
        if (newLimit < 0 || newLimit > bb.capacity()) {
            throw new IllegalArgumentException("limit " + newLimit + " is out of range");
        }
        limit = newLimit;
        if (position > limit) {
            position = limit;
        }
        return this;
    }

    @Override
    public int remaining() {
        ensureOpen();
        return limit - position;
    }

    @Override
    public boolean hasRemaining() {
        ensureOpen();
        return position < limit;
    }

    @Override
    public Buffer clear() {
        ensureOpen();
        position = 0;
        limit = bb.capacity();
        return this;
    }

    @Override
    public Buffer flip() {
        ensureOpen();
        limit = position;
        position = 0;
        return this;
    }

    @Override
    public Buffer rewind() {
        ensureOpen();
        position = 0;
        return this;
    }

    // ---- relative accessors ----

    @Override
    public byte get() {
        int index = next(1);
        return bb.get(index);
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        bb.put(index, value);
        return this;
    }

    @Override
    public char getChar() {
        return bb.getChar(next(2));
    }

    @Override
    public Buffer putChar(char value) {
        bb.putChar(nextWritable(2), value);
        return this;
    }

    @Override
    public short getShort() {
        return bb.getShort(next(2));
    }

    @Override
    public Buffer putShort(short value) {
        bb.putShort(nextWritable(2), value);
        return this;
    }

    @Override
    public int getInt() {
        return bb.getInt(next(4));
    }

    @Override
    public Buffer putInt(int value) {
        bb.putInt(nextWritable(4), value);
        return this;
    }

    @Override
    public long getLong() {
        return bb.getLong(next(8));
    }

    @Override
    public Buffer putLong(long value) {
        bb.putLong(nextWritable(8), value);
        return this;
    }

    @Override
    public float getFloat() {
        return bb.getFloat(next(4));
    }

    @Override
    public Buffer putFloat(float value) {
        bb.putFloat(nextWritable(4), value);
        return this;
    }

    @Override
    public double getDouble() {
        return bb.getDouble(next(8));
    }

    @Override
    public Buffer putDouble(double value) {
        bb.putDouble(nextWritable(8), value);
        return this;
    }

    @Override
    public Buffer get(byte[] dst) {
        return get(dst, 0, dst.length);
    }

    @Override
    public Buffer get(byte[] dst, int dstOffset, int length) {
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        int index = next(length);
        bb.get(index, dst, dstOffset, length);
        return this;
    }

    @Override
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

    @Override
    public Buffer put(byte[] src) {
        return put(src, 0, src.length);
    }

    @Override
    public Buffer put(byte[] src, int srcOffset, int length) {
        Objects.checkFromIndexSize(srcOffset, length, src.length);
        int index = nextWritable(length);
        bb.put(index, src, srcOffset, length);
        return this;
    }

    @Override
    public Buffer put(ByteBuffer src) {
        Objects.requireNonNull(src, "src");
        int length = src.remaining();
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        bb.put(position, src, src.position(), length);
        position += length;
        src.position(src.position() + length);
        return this;
    }

    @Override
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
        switch (src) {
            case HeapByteBuffer source -> {
                source.ensureOpenForCopies();
                // fast path: ByteBuffer to ByteBuffer, even when the ranges overlap
                bb.put(position, source.bb, source.position, length);
                position += length;
                source.position += length;
                return this;
            }

            // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
            case DirectByteBuffer source -> {
                source.ensureOpenForCopies();
                bb.put(position, source.bb, src.position(), length);
            }
            case SegmentBuffer source -> bb.put(position, source.copyView(), src.position(), length);
            case ByteBufBuffer source when source.nioBufferOrNull() != null -> {
                source.ensureOpenForCopies();
                bb.put(position, source.nioBufferOrNull(), src.position(), length);
            }
            default -> {
                byte[] tmp = new byte[length];
                // absolute read: the shared advance below moves the source position once
                src.get(src.position(), tmp, 0, length);
                bb.put(position, tmp, 0, length);
            }
        }
        src.position(src.position() + length);
        position += length;
        return this;
    }

    // ---- absolute accessors ----

    @Override
    public byte get(int index) {
        ensureOpen();
        checkIndex(index, 1);
        return bb.get(index);
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        bb.put(index, value);
        return this;
    }

    @Override
    public char getChar(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return bb.getChar(index);
    }

    @Override
    public Buffer putChar(int index, char value) {
        ensureWritable();
        checkIndex(index, 2);
        bb.putChar(index, value);
        return this;
    }

    @Override
    public short getShort(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return bb.getShort(index);
    }

    @Override
    public Buffer putShort(int index, short value) {
        ensureWritable();
        checkIndex(index, 2);
        bb.putShort(index, value);
        return this;
    }

    @Override
    public int getInt(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return bb.getInt(index);
    }

    @Override
    public Buffer putInt(int index, int value) {
        ensureWritable();
        checkIndex(index, 4);
        bb.putInt(index, value);
        return this;
    }

    @Override
    public long getLong(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return bb.getLong(index);
    }

    @Override
    public Buffer putLong(int index, long value) {
        ensureWritable();
        checkIndex(index, 8);
        bb.putLong(index, value);
        return this;
    }

    @Override
    public float getFloat(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return bb.getFloat(index);
    }

    @Override
    public Buffer putFloat(int index, float value) {
        ensureWritable();
        checkIndex(index, 4);
        bb.putFloat(index, value);
        return this;
    }

    @Override
    public double getDouble(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return bb.getDouble(index);
    }

    @Override
    public Buffer putDouble(int index, double value) {
        ensureWritable();
        checkIndex(index, 8);
        bb.putDouble(index, value);
        return this;
    }

    @Override
    public Buffer get(int index, byte[] dst) {
        return get(index, dst, 0, dst.length);
    }

    @Override
    public Buffer get(int index, byte[] dst, int dstOffset, int length) {
        ensureOpen();
        checkIndex(index, length);
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        bb.get(index, dst, dstOffset, length);
        return this;
    }

    @Override
    public Buffer get(int index, ByteBuffer dst) {
        Objects.requireNonNull(dst, "dst");
        return get(index, dst, dst.position(), dst.remaining());
    }

    @Override
    public Buffer get(int index, ByteBuffer dst, int dstIndex, int length) {
        ensureOpen();
        checkIndex(index, length);
        Objects.checkFromIndexSize(dstIndex, length, dst.limit());
        read(index, dst, dstIndex, length);
        return this;
    }

    @Override
    public Buffer put(int index, byte[] src) {
        return put(index, src, 0, src.length);
    }

    @Override
    public Buffer put(int index, byte[] src, int srcOffset, int length) {
        ensureWritable();
        checkIndex(index, length);
        Objects.checkFromIndexSize(srcOffset, length, src.length);
        bb.put(index, src, srcOffset, length);
        return this;
    }

    @Override
    public Buffer put(int index, ByteBuffer src) {
        return put(index, src, src.position(), src.remaining());
    }

    @Override
    public Buffer put(int index, ByteBuffer src, int srcIndex, int length) {
        ensureWritable();
        checkIndex(index, length);
        Objects.checkFromIndexSize(srcIndex, length, src.limit());
        bb.put(index, src, srcIndex, length);
        return this;
    }

    @Override
    public Buffer put(int index, Buffer src) {
        Objects.requireNonNull(src, "src");
        return put(index, src, src.position(), src.remaining());
    }

    @Override
    public Buffer put(int index, Buffer src, int srcIndex, int length) {
        ensureWritable();
        checkIndex(index, length);
        if (src instanceof HeapByteBuffer source) {
            source.ensureOpenForCopies();
            // fast path: ByteBuffer to ByteBuffer, even when the ranges overlap
            bb.put(index, source.bb, srcIndex, length);
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof DirectByteBuffer source) {
            source.ensureOpenForCopies();
            bb.put(index, source.bb, srcIndex, length);
        } else if (src instanceof SegmentBuffer source) {
            bb.put(index, source.copyView(), srcIndex, length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            source.ensureOpenForCopies();
            bb.put(index, source.nioBufferOrNull(), srcIndex, length);
        } else {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            bb.put(index, tmp, 0, length);
        }
        return this;
    }

    // ---- views ----

    @Override
    public Buffer slice() {
        return slice(position(), remaining());
    }

    @Override
    public Buffer slice(int index, int length) {
        ensureOpen();
        checkIndex(index, length);
        return newView(index, length, null);
    }

    @Override
    public Buffer duplicate() {
        ensureOpen();
        HeapByteBuffer duplicate = newView(0, bb.capacity(), null);
        duplicate.position = position;
        duplicate.limit = limit;
        return duplicate;
    }

    @Override
    public Buffer asReadOnly() {
        ensureOpen();
        if (bb.isReadOnly()) {
            return this;
        }
        // wrapping the storage makes the view read-only, which is the only state this buffer lacks
        ByteBuffer view = bb.asReadOnlyBuffer().order(order());
        HeapByteBuffer readOnly = new HeapByteBuffer(view, root, null);
        readOnly.position = position;
        readOnly.limit = limit;
        return readOnly;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer view = bb.duplicate();
        view.position(0).limit(bb.capacity());
        // a slice of a read-only buffer is read-only, and a derived ByteBuffer is big-endian
        return view.slice().order(bb.order());
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        // the segment of a read-only buffer is read-only
        return MemorySegment.ofBuffer(bb);
    }

    // ---- copy ----

    @Override
    public Buffer copy() {
        return copy(position(), remaining());
    }

    @Override
    public Buffer copy(int index, int length) {
        ensureOpen();
        checkIndex(index, length);
        HeapByteBuffer copy = new HeapByteBuffer(ByteBuffer.wrap(new byte[length]));
        copy.order(order());
        copy.bb.put(0, bb, index, length);
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        byte[] result = new byte[limit - position];
        bb.get(position, result, 0, result.length);
        return result;
    }

    // ---- order ----

    @Override
    public ByteOrder order() {
        return bb.order();
    }

    @Override
    public Buffer order(ByteOrder order) {
        ensureOpen();
        bb.order(Objects.requireNonNull(order, "order"));
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // even from a buffer into itself, as if through a temporary
            bb.put(0, bb, position, length);
        }
        position = length;
        limit = bb.capacity();
        return this;
    }

    /** a block of zeros, for zero to hand out in chunks instead of byte by byte */
    private static final byte[] ZEROS = new byte[4096];

    @Override
    public Buffer zero() {
        ensureWritable();
        int index = 0;
        int remaining = bb.capacity();
        while (remaining > 0) {
            int chunk = Math.min(remaining, ZEROS.length);
            bb.put(index, ZEROS, 0, chunk);
            index += chunk;
            remaining -= chunk;
        }
        return this;
    }

    @Override
    public void close() {
        // CAS protocol: the first closer wins, every later close is a no-op, no monitor
        if (closed || !(boolean) CLOSED.compareAndSet(this, false, true)) {
            return;
        }
        // a view owns no storage: its controller closes it
        if (root != this) {
            return;
        }
        // a pooled cell goes back to its pool; an owned buffer leaves the heap to the GC
        if (pool != null) {
            returnToPool();
        }
    }

    /** returns the cell of a pooled buffer, unless a manual recycle claimed the return first */
    private void returnToPool() {
        // a manual recycle claimed the return already: closing now only marks the buffer unusable
        if (returned) {
            return;
        }
        try {
            pool.recycle(this);
        } catch (IllegalArgumentException claimed) {
            // a concurrent manual recycle won the claim first: close remains a no-op
        }
    }

    /** whether the pool has taken the cell of this pooled buffer back already */
    private volatile boolean returned;

    /**
     * Internal protocol of the {@link BufferPool} implementations, not application API: claims
     * the return of the cell, once. @return false when the buffer was not lent by the pool, or
     * has been returned already.
     */
    public boolean takeBack(BufferPool pool) {
        if (this.pool != pool || returned) {
            return false;
        }
        returned = true;
        return true;
    }

    /** internal protocol of the pools: the cell of a pooled buffer, null for anything else */
    public byte[] pooledCell() {
        return pool != null ? bb.array() : null;
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", capacity=" + bb.capacity()
            + ", position=" + position + ", limit=" + limit
            + (bb.isReadOnly() ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    void ensureOpenForCopies() {
        ensureOpen();
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Buffer is closed");
        }
        // a controller points root at itself; a view watches the controller of the storage
        HeapByteBuffer controller = root;
        if (controller != null && controller != this) {
            controller.ensureOpen();
        }
    }

    private void ensureWritable() {
        ensureOpen();
        if (bb.isReadOnly()) {
            throw new ReadOnlyBufferException();
        }
    }

    private void checkIndex(int index, int bytes) {
        int capacity = bb.capacity();
        if (index < 0 || bytes < 0 || bytes > capacity - index) {
            throw new IndexOutOfBoundsException(
                "index " + index + ", " + bytes + " bytes, capacity " + capacity);
        }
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

    /** copies length bytes of this buffer from index into dst at dstIndex; the ranges are checked by the caller */
    private void read(int index, ByteBuffer dst, int dstIndex, int length) {
        if (dst.hasArray()) {
            // zero allocation: the absolute bulk get of the JDK copies straight into the array;
            // a read-only or direct dst has no array and takes the duplicate path below
            bb.get(index, dst.array(), dst.arrayOffset() + dstIndex, length);
            return;
        }
        // ByteBuffer has no absolute bulk get into a ByteBuffer, so both sides go through a duplicate
        ByteBuffer source = bb.duplicate();
        source.limit(index + length).position(index);
        ByteBuffer target = dst.duplicate();
        target.limit(dstIndex + length).position(dstIndex);
        target.put(source);
    }
}
