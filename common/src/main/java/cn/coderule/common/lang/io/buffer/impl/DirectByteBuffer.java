package cn.coderule.common.lang.io.buffer.impl;

import cn.coderule.common.lang.io.buffer.BufferPool;
import cn.coderule.common.lang.io.buffer.BufferType;
import cn.coderule.common.lang.io.buffer.Buffer;
import java.lang.foreign.MemorySegment;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * plan-2 standalone implementation: a direct ByteBuffer carries the content, the accessors go
 * through a duplicate of it and the byte order is the ByteBuffer's own.
 */
public final class DirectByteBuffer implements Buffer {

    /** the buffer this one reads and writes; one per instance, so that the order is its own */
    final ByteBuffer bb;
    /** the buffer that was allocated by this buffer, only the owner releases it */
    private final ByteBuffer allocated;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    final BufferPool pool;
    /** the cell the pool lent out; only set on a pooled wrapper */
    private final ByteBuffer cell;
    final int offset;
    private final int capacity;
    private final boolean readOnly;
    private final boolean owner;
    /** the buffer that owns the storage; null when this buffer is the owner or the storage is foreign */
    private final DirectByteBuffer root;
    private volatile boolean closed;
    private int position;
    private int limit;

    /** storage of the caller, foreign or allocated */
    DirectByteBuffer(ByteBuffer buffer, int offset, int capacity, boolean readOnly, boolean owner) {
        this(buffer, offset, capacity, readOnly, owner, null);
    }

    DirectByteBuffer(ByteBuffer buffer, int offset, int capacity, boolean readOnly, boolean owner, BufferPool pool) {
        // bb's own position and limit are never used: every access is absolute through offset,
        // and read()/asByteBuffer() work on their own duplicates. the owner keeps the buffer as-is
        // instead of duplicating it, and a view slices it relative to the current position.
        this.bb = owner ? buffer : buffer.slice();
        this.bb.order(ByteOrder.BIG_ENDIAN);
        this.allocated = owner ? buffer : null;
        this.cell = pool != null ? buffer : null;
        this.pool = pool;
        this.offset = offset;
        this.capacity = capacity;
        this.readOnly = readOnly;
        this.owner = owner;
        this.root = null;
        this.limit = capacity;
    }

    private DirectByteBuffer(DirectByteBuffer source, int offset, int capacity, boolean readOnly, DirectByteBuffer root, BufferPool pool) {
        this.bb = source.bb.duplicate();
        this.bb.order(source.order());
        this.allocated = null;
        this.cell = null;
        this.pool = pool;
        this.offset = offset;
        this.capacity = capacity;
        this.readOnly = readOnly;
        this.owner = false;
        this.root = root;
        this.limit = capacity;
    }

    /** creates zeroed direct storage of the size, and owns it */
    public static Buffer allocate(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        return new DirectByteBuffer(ByteBuffer.allocateDirect(capacity), 0, capacity, false, true, null);
    }

    /**
     * What remains in the buffer, from its position to its limit. The buffer does not own the
     * storage: closing it frees nothing, also for a direct buffer.
     */
    public static Buffer wrap(ByteBuffer buffer) {
        Objects.requireNonNull(buffer, "buffer");
        return new DirectByteBuffer(buffer, 0, buffer.remaining(), buffer.isReadOnly(), false, null);
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell */
    public static Buffer pooled(ByteBuffer cell, BufferPool pool) {
        return new DirectByteBuffer(cell, 0, cell.capacity(), false, false, pool);
    }

    @Override
    public BufferType type() {
        return BufferType.BUFFER;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return capacity;
    }

    @Override
    public boolean isDirect() {
        return bb.isDirect();
    }

    @Override
    public boolean isReadOnly() {
        return readOnly;
    }

    @Override
    public boolean hasArray() {
        return false;
    }

    @Override
    public byte[] array() {
        ensureOpen();
        throw new UnsupportedOperationException("type " + type() + " is not backed by an accessible array");
    }

    @Override
    public int arrayOffset() {
        ensureOpen();
        throw new UnsupportedOperationException("type " + type() + " is not backed by an accessible array");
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
        if (newLimit < 0 || newLimit > capacity) {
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
        limit = capacity;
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
        return bb.get(offset + index);
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        bb.put(offset + index, value);
        return this;
    }

    @Override
    public char getChar() {
        return bb.getChar(offset + next(2));
    }

    @Override
    public Buffer putChar(char value) {
        bb.putChar(offset + nextWritable(2), value);
        return this;
    }

    @Override
    public short getShort() {
        return bb.getShort(offset + next(2));
    }

    @Override
    public Buffer putShort(short value) {
        bb.putShort(offset + nextWritable(2), value);
        return this;
    }

    @Override
    public int getInt() {
        return bb.getInt(offset + next(4));
    }

    @Override
    public Buffer putInt(int value) {
        bb.putInt(offset + nextWritable(4), value);
        return this;
    }

    @Override
    public long getLong() {
        return bb.getLong(offset + next(8));
    }

    @Override
    public Buffer putLong(long value) {
        bb.putLong(offset + nextWritable(8), value);
        return this;
    }

    @Override
    public float getFloat() {
        return bb.getFloat(offset + next(4));
    }

    @Override
    public Buffer putFloat(float value) {
        bb.putFloat(offset + nextWritable(4), value);
        return this;
    }

    @Override
    public double getDouble() {
        return bb.getDouble(offset + next(8));
    }

    @Override
    public Buffer putDouble(double value) {
        bb.putDouble(offset + nextWritable(8), value);
        return this;
    }

    @Override
    public Buffer get(byte[] dst) {
        return get(dst, 0, dst.length);
    }

    @Override
    public Buffer get(byte[] dst, int dstOffset, int length) {
        java.util.Objects.checkFromIndexSize(dstOffset, length, dst.length);
        int index = next(length);
        bb.get(offset + index, dst, dstOffset, length);
        return this;
    }

    @Override
    public Buffer get(ByteBuffer dst) {
        java.util.Objects.requireNonNull(dst, "dst");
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
        java.util.Objects.checkFromIndexSize(srcOffset, length, src.length);
        int index = nextWritable(length);
        bb.put(offset + index, src, srcOffset, length);
        return this;
    }

    @Override
    public Buffer put(ByteBuffer src) {
        java.util.Objects.requireNonNull(src, "src");
        int length = src.remaining();
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        bb.put(offset + position, src, src.position(), length);
        position += length;
        src.position(src.position() + length);
        return this;
    }

    @Override
    public Buffer put(Buffer src) {
        java.util.Objects.requireNonNull(src, "src");
        if (src == this) {
            throw new IllegalArgumentException("a buffer can not be copied into itself");
        }
        int length = src.remaining();
        ensureWritable();
        if (length > limit - position) {
            throw new BufferOverflowException();
        }
        if (src instanceof DirectByteBuffer source) {
            source.ensureOpenForCopies();
            // fast path: ByteBuffer to ByteBuffer, even when the ranges overlap
            bb.put(offset + position, source.bb, source.offset + source.position, length);
            position += length;
            source.position += length;
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof HeapByteBuffer source) {
            bb.put(offset + position, source.array, source.offset + src.position(), length);
        } else if (src instanceof SegmentBuffer source) {
            bb.put(offset + position, source.nio(), source.offset + src.position(), length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            bb.put(offset + position, source.nioBufferOrNull(), src.position(), length);
        } else {
            byte[] tmp = new byte[length];
            src.get(tmp);
            bb.put(offset + position, tmp, 0, length);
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
        return bb.get(offset + index);
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        bb.put(offset + index, value);
        return this;
    }

    @Override
    public char getChar(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return bb.getChar(offset + index);
    }

    @Override
    public Buffer putChar(int index, char value) {
        ensureWritable();
        checkIndex(index, 2);
        bb.putChar(offset + index, value);
        return this;
    }

    @Override
    public short getShort(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return bb.getShort(offset + index);
    }

    @Override
    public Buffer putShort(int index, short value) {
        ensureWritable();
        checkIndex(index, 2);
        bb.putShort(offset + index, value);
        return this;
    }

    @Override
    public int getInt(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return bb.getInt(offset + index);
    }

    @Override
    public Buffer putInt(int index, int value) {
        ensureWritable();
        checkIndex(index, 4);
        bb.putInt(offset + index, value);
        return this;
    }

    @Override
    public long getLong(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return bb.getLong(offset + index);
    }

    @Override
    public Buffer putLong(int index, long value) {
        ensureWritable();
        checkIndex(index, 8);
        bb.putLong(offset + index, value);
        return this;
    }

    @Override
    public float getFloat(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return bb.getFloat(offset + index);
    }

    @Override
    public Buffer putFloat(int index, float value) {
        ensureWritable();
        checkIndex(index, 4);
        bb.putFloat(offset + index, value);
        return this;
    }

    @Override
    public double getDouble(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return bb.getDouble(offset + index);
    }

    @Override
    public Buffer putDouble(int index, double value) {
        ensureWritable();
        checkIndex(index, 8);
        bb.putDouble(offset + index, value);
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
        java.util.Objects.checkFromIndexSize(dstOffset, length, dst.length);
        bb.get(offset + index, dst, dstOffset, length);
        return this;
    }

    @Override
    public Buffer get(int index, ByteBuffer dst) {
        java.util.Objects.requireNonNull(dst, "dst");
        return get(index, dst, dst.position(), dst.remaining());
    }

    @Override
    public Buffer get(int index, ByteBuffer dst, int dstIndex, int length) {
        ensureOpen();
        checkIndex(index, length);
        java.util.Objects.checkFromIndexSize(dstIndex, length, dst.limit());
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
        java.util.Objects.checkFromIndexSize(srcOffset, length, src.length);
        bb.put(offset + index, src, srcOffset, length);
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
        java.util.Objects.checkFromIndexSize(srcIndex, length, src.limit());
        bb.put(offset + index, src, srcIndex, length);
        return this;
    }

    @Override
    public Buffer put(int index, Buffer src) {
        java.util.Objects.requireNonNull(src, "src");
        return put(index, src, src.position(), src.remaining());
    }

    @Override
    public Buffer put(int index, Buffer src, int srcIndex, int length) {
        ensureWritable();
        checkIndex(index, length);
        if (src instanceof DirectByteBuffer source) {
            source.ensureOpenForCopies();
            // fast path: ByteBuffer to ByteBuffer, even when the ranges overlap
            bb.put(offset + index, source.bb, source.offset + srcIndex, length);
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof HeapByteBuffer source) {
            bb.put(offset + index, source.array, source.offset + srcIndex, length);
        } else if (src instanceof SegmentBuffer source) {
            bb.put(offset + index, source.nio(), source.offset + srcIndex, length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            bb.put(offset + index, source.nioBufferOrNull(), srcIndex, length);
        } else {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            bb.put(offset + index, tmp, 0, length);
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
        return new DirectByteBuffer(this, offset + index, length, readOnly, rootOrThis(), null);
    }

    @Override
    public Buffer duplicate() {
        ensureOpen();
        DirectByteBuffer duplicate = new DirectByteBuffer(this, offset, capacity, readOnly, rootOrThis(), null);
        duplicate.position = position;
        duplicate.limit = limit;
        return duplicate;
    }

    @Override
    public Buffer asReadOnly() {
        ensureOpen();
        if (readOnly) {
            return this;
        }
        DirectByteBuffer view = new DirectByteBuffer(this, offset, capacity, true, rootOrThis(), null);
        view.position = position;
        view.limit = limit;
        return view;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer view = bb.duplicate();
        view.position(offset).limit(offset + capacity);
        ByteBuffer slice = readOnly ? view.asReadOnlyBuffer().slice() : view.slice();
        // a derived ByteBuffer is always big-endian
        return slice.order(bb.order());
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        MemorySegment segment = MemorySegment.ofBuffer(bb).asSlice(offset, capacity);
        return readOnly ? segment.asReadOnly() : segment;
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
        DirectByteBuffer copy = new DirectByteBuffer(ByteBuffer.allocateDirect(length), 0, length, false, true, null);
        copy.order(bb.order());
        copy.bb.put(0, bb, offset + index, length);
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        byte[] result = new byte[limit - position];
        bb.get(offset + position, result, 0, result.length);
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
        bb.order(java.util.Objects.requireNonNull(order, "order"));
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // even from a buffer into itself, as if through a temporary
            bb.put(offset, bb, offset + position, length);
        }
        position = length;
        limit = capacity;
        return this;
    }

    /** a block of zeros, for zero to hand out in chunks instead of byte by byte */
    private static final byte[] ZEROS = new byte[4096];

    @Override
    public Buffer zero() {
        ensureWritable();
        int index = offset;
        int remaining = capacity;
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
        if (closed) {
            return;
        }
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
        }
        // outside the monitor: the pool bookkeeping and the free attempt do not close races
        if (pool != null) {
            pool.recycle(this);
        } else if (owner && allocated != null) {
            free();
        }
    }

    /** whether the pool has taken the cell of this pooled buffer back already */
    private boolean returned;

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
    public ByteBuffer pooledCell() {
        return cell;
    }

    /**
     * Releases the buffer when the runtime allows it. The JDK has no public API for it, and from
     * JDK 25 on the helper refuses: there the Cleaner of the JVM frees the buffer instead, once it
     * is unreachable. Either way the storage stays closed for every buffer that looks into it.
     */
    private void free() {
        // ByteUtil.cleanBuffer(allocated);
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", offset=" + offset + ", capacity=" + capacity
            + ", position=" + position + ", limit=" + limit
            + (readOnly ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    /** the buffer that controls the lifetime of the storage, for the views to watch */
    private DirectByteBuffer rootOrThis() {
        if (owner || pool != null) {
            // the owner, or the pooled wrapper whose return the pool is watching
            return this;
        }
        return root;
    }

    void ensureOpenForCopies() {
        ensureOpen();
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Buffer is closed");
        }
        DirectByteBuffer ownerBuffer = root;
        if (ownerBuffer != null) {
            ownerBuffer.ensureOpen();
        }
    }

    private void ensureWritable() {
        ensureOpen();
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
    }

    private void checkIndex(int index, int bytes) {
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
        // ByteBuffer has no absolute bulk get, so both sides are addressed through a duplicate
        ByteBuffer source = bb.duplicate();
        source.limit(offset + index + length).position(offset + index);
        ByteBuffer target = dst.duplicate();
        target.limit(dstIndex + length).position(dstIndex);
        target.put(source);
    }
}
