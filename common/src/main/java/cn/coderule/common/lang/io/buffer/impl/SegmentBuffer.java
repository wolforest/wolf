package cn.coderule.common.lang.io.buffer.impl;

import cn.coderule.common.lang.io.buffer.BufferPool;
import cn.coderule.common.lang.io.buffer.BufferType;
import cn.coderule.common.lang.io.buffer.Buffer;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;

/**
 * plan-2 standalone implementation: a native MemorySegment carries the content, the accessors go
 * through the segment with ordered value layouts, a ByteBuffer view of the segment is kept along
 * for the copies that a ByteBuffer does better.
 *
 * <p>A {@link BufferPool}, such as {@link SegmentPool}, lends fixed size cells out as buffers:
 * acquiring one wraps a free cell, and closing it returns the cell to the pool. The content of a
 * pooled buffer is the residue of its previous use, not zeroed.
 */
public final class SegmentBuffer implements Buffer {

    final MemorySegment segment;
    /** the arena that keeps the segment alive; only set on the buffer that allocated it */
    private final Arena arena;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    private final BufferPool pool;
    /** a ByteBuffer view of the whole segment, for the copies and asByteBuffer; owner buffers
     *  create it eagerly, pooled buffers and views on first use */
    private volatile ByteBuffer nio;
    final int offset;
    private final int capacity;
    private final boolean readOnly;
    private final boolean owner;
    /** the buffer that owns the storage; null when this buffer is the owner or the storage is foreign */
    private final SegmentBuffer root;
    private volatile boolean closed;
    private ByteOrder order = ByteOrder.BIG_ENDIAN;
    /** the two ordered layouts of every multibyte type, shared by every buffer of this class */
    private static final ValueLayout.OfChar CHAR_BE = ValueLayout.JAVA_CHAR_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfChar CHAR_LE = ValueLayout.JAVA_CHAR_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfShort SHORT_BE = ValueLayout.JAVA_SHORT_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfShort SHORT_LE = ValueLayout.JAVA_SHORT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfInt INT_BE = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfInt INT_LE = ValueLayout.JAVA_INT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfLong LONG_BE = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfLong LONG_LE = ValueLayout.JAVA_LONG_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfFloat FLOAT_BE = ValueLayout.JAVA_FLOAT_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfFloat FLOAT_LE = ValueLayout.JAVA_FLOAT_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private static final ValueLayout.OfDouble DOUBLE_BE = ValueLayout.JAVA_DOUBLE_UNALIGNED.withOrder(ByteOrder.BIG_ENDIAN);
    private static final ValueLayout.OfDouble DOUBLE_LE = ValueLayout.JAVA_DOUBLE_UNALIGNED.withOrder(ByteOrder.LITTLE_ENDIAN);
    private int position;
    private int limit;

    private SegmentBuffer(MemorySegment segment, Arena arena, BufferPool pool, int offset, int capacity, boolean readOnly, boolean owner, SegmentBuffer root) {
        this.segment = segment;
        this.arena = arena;
        this.pool = pool;
        this.offset = offset;
        this.capacity = capacity;
        this.readOnly = readOnly;
        this.owner = owner;
        this.root = root;
        this.limit = capacity;
    }

    /**
     * creates zeroed native storage of the size, and owns it. The arena is confined: the storage
     * is touched only from the creating thread, its views as well. Readers on other threads take
     * a pooled buffer, whose cells live in a shared arena, or another storage type.
     *
     * <p>The ByteBuffer view is created eagerly: measured on this class, an owner buffer that
     * allocates and closes in the same op is faster with the view in place, while pooled buffers
     * and views create it lazily on first use.
     */
    public static Buffer allocate(int size) {
        SegmentBuffer buffer = new SegmentBuffer(Arena.ofConfined(), size);
        buffer.nio = buffer.segment.asByteBuffer().order(buffer.order);
        return buffer;
    }

    /** the storage is allocated inside the arena, which keeps it alive */
    private SegmentBuffer(Arena arena, int size) {
        this(arena.allocate(size), arena, null, 0, size, false, true, null);
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell. For the pool implementations */
    public static Buffer pooled(MemorySegment cell, BufferPool pool) {
        return new SegmentBuffer(cell, null, pool, 0, (int) cell.byteSize(), false, false, null);
    }

    @Override
    public BufferType type() {
        return BufferType.SEGMENT;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return capacity;
    }

    @Override
    public boolean isDirect() {
        return true;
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
        return segment.get(ValueLayout.JAVA_BYTE, offset + index);
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        segment.set(ValueLayout.JAVA_BYTE, offset + index, value);
        return this;
    }

    @Override
    public char getChar() {
        return charAt(next(2));
    }

    @Override
    public Buffer putChar(char value) {
        putCharAt(nextWritable(2), value);
        return this;
    }

    @Override
    public short getShort() {
        return shortAt(next(2));
    }

    @Override
    public Buffer putShort(short value) {
        putShortAt(nextWritable(2), value);
        return this;
    }

    @Override
    public int getInt() {
        return intAt(next(4));
    }

    @Override
    public Buffer putInt(int value) {
        putIntAt(nextWritable(4), value);
        return this;
    }

    @Override
    public long getLong() {
        return longAt(next(8));
    }

    @Override
    public Buffer putLong(long value) {
        putLongAt(nextWritable(8), value);
        return this;
    }

    @Override
    public float getFloat() {
        return floatAt(next(4));
    }

    @Override
    public Buffer putFloat(float value) {
        putFloatAt(nextWritable(4), value);
        return this;
    }

    @Override
    public double getDouble() {
        return doubleAt(next(8));
    }

    @Override
    public Buffer putDouble(double value) {
        putDoubleAt(nextWritable(8), value);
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
        MemorySegment.ofArray(dst).asSlice(dstOffset, length).copyFrom(segment.asSlice(offset + index, (long) length));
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
        byte[] tmp = new byte[length];
        nio().get(offset + position, tmp, 0, length);
        dst.put(tmp);
        position += length;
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
        segment.asSlice(offset + index, (long) length).copyFrom(MemorySegment.ofArray(src).asSlice(srcOffset, (long) length));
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
        nio().put(offset + position, src, src.position(), length);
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
        if (src instanceof SegmentBuffer source) {
            source.ensureOpenForCopies();
            // fast path over the same storage, even when the ranges overlap
            nio().put(offset + position, source.nio(), source.offset + source.position, length);
            position += length;
            source.position += length;
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof DirectByteBuffer source) {
            nio().put(offset + position, source.bb, source.offset + src.position(), length);
        } else if (src instanceof HeapByteBuffer source) {
            nio().put(offset + position, source.array, source.offset + src.position(), length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            nio().put(offset + position, source.nioBufferOrNull(), src.position(), length);
        } else {
            byte[] tmp = new byte[length];
            src.get(tmp);
            segment.asSlice(offset + position, (long) length).copyFrom(MemorySegment.ofArray(tmp));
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
        return segment.get(ValueLayout.JAVA_BYTE, offset + index);
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        segment.set(ValueLayout.JAVA_BYTE, offset + index, value);
        return this;
    }

    @Override
    public char getChar(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return charAt(index);
    }

    @Override
    public Buffer putChar(int index, char value) {
        ensureWritable();
        checkIndex(index, 2);
        putCharAt(index, value);
        return this;
    }

    @Override
    public short getShort(int index) {
        ensureOpen();
        checkIndex(index, 2);
        return shortAt(index);
    }

    @Override
    public Buffer putShort(int index, short value) {
        ensureWritable();
        checkIndex(index, 2);
        putShortAt(index, value);
        return this;
    }

    @Override
    public int getInt(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return intAt(index);
    }

    @Override
    public Buffer putInt(int index, int value) {
        ensureWritable();
        checkIndex(index, 4);
        putIntAt(index, value);
        return this;
    }

    @Override
    public long getLong(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return longAt(index);
    }

    @Override
    public Buffer putLong(int index, long value) {
        ensureWritable();
        checkIndex(index, 8);
        putLongAt(index, value);
        return this;
    }

    @Override
    public float getFloat(int index) {
        ensureOpen();
        checkIndex(index, 4);
        return floatAt(index);
    }

    @Override
    public Buffer putFloat(int index, float value) {
        ensureWritable();
        checkIndex(index, 4);
        putFloatAt(index, value);
        return this;
    }

    @Override
    public double getDouble(int index) {
        ensureOpen();
        checkIndex(index, 8);
        return doubleAt(index);
    }

    @Override
    public Buffer putDouble(int index, double value) {
        ensureWritable();
        checkIndex(index, 8);
        putDoubleAt(index, value);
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
        MemorySegment.ofArray(dst).asSlice(dstOffset, length).copyFrom(segment.asSlice(offset + index, (long) length));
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
        ByteBuffer target = dst.duplicate();
        target.limit(dstIndex + length).position(dstIndex);
        byte[] tmp = new byte[length];
        nio().get(offset + index, tmp, 0, length);
        target.put(tmp);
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
        segment.asSlice(offset + index, (long) length).copyFrom(MemorySegment.ofArray(src).asSlice(srcOffset, (long) length));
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
        nio().put(offset + index, src, srcIndex, length);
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
        if (src instanceof SegmentBuffer source) {
            source.ensureOpenForCopies();
            // fast path over the same storage, even when the ranges overlap
            nio().put(offset + index, source.nio(), source.offset + srcIndex, length);
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof DirectByteBuffer source) {
            nio().put(offset + index, source.bb, source.offset + srcIndex, length);
        } else if (src instanceof HeapByteBuffer source) {
            nio().put(offset + index, source.array, source.offset + srcIndex, length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            nio().put(offset + index, source.nioBufferOrNull(), srcIndex, length);
        } else {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            segment.asSlice(offset + index, (long) length).copyFrom(MemorySegment.ofArray(tmp));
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
        SegmentBuffer view = new SegmentBuffer(segment.asSlice(offset + index, (long) length), null, null, 0, length, readOnly, false, rootOrThis());
        view.order = order;
        return view;
    }

    @Override
    public Buffer duplicate() {
        ensureOpen();
        SegmentBuffer duplicate = new SegmentBuffer(segment, null, null, offset, capacity, readOnly, false, rootOrThis());
        duplicate.order = order;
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
        SegmentBuffer view = new SegmentBuffer(segment, null, null, offset, capacity, true, false, rootOrThis());
        view.order = order;
        view.position = position;
        view.limit = limit;
        return view;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer view = nio().duplicate();
        view.position(offset).limit(offset + capacity);
        ByteBuffer slice = readOnly ? view.asReadOnlyBuffer().slice() : view.slice();
        // a derived ByteBuffer is always big-endian
        return slice.order(order);
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        MemorySegment slice = segment.asSlice(offset, capacity);
        return readOnly ? slice.asReadOnly() : slice;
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
        SegmentBuffer copy = (SegmentBuffer) SegmentBuffer.allocate(length);
        copy.order(order);
        copy.nio().put(0, nio(), offset + index, length);
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        byte[] result = new byte[limit - position];
        nio().get(offset + position, result, 0, result.length);
        return result;
    }

    // ---- order ----

    @Override
    public ByteOrder order() {
        return order;
    }

    @Override
    public Buffer order(ByteOrder order) {
        ensureOpen();
        this.order = java.util.Objects.requireNonNull(order, "order");
        ByteBuffer view = nio;
        if (view != null) {
            view.order(this.order);
        }
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // even from a buffer into itself, as if through a temporary
            nio().put(offset, nio(), offset + position, length);
        }
        position = length;
        limit = capacity;
        return this;
    }

    @Override
    public Buffer zero() {
        ensureWritable();
        segment.asSlice(offset, capacity).fill((byte) 0);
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
        // outside the monitor: the pool bookkeeping does not close races
        if (pool != null) {
            pool.recycle(this);
        } else if (owner && arena != null) {
            arena.close();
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
    public MemorySegment pooledCell() {
        return pool != null ? segment : null;
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", offset=" + offset + ", capacity=" + capacity
            + ", position=" + position + ", limit=" + limit
            + (readOnly ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    /** the ByteBuffer view of the whole storage, created on first use; byte order follows this buffer */
    ByteBuffer nio() {
        ByteBuffer view = nio;
        if (view == null) {
            view = segment.asByteBuffer().order(order);
            nio = view;
        }
        return view;
    }

    /** the buffer that controls the lifetime of the storage, for the views to watch */
    private SegmentBuffer rootOrThis() {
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
        SegmentBuffer ownerBuffer = root;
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

    // ---- the byte order, through ordered value layouts ----

    private char charAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? CHAR_BE : CHAR_LE, offset + index);
    }

    private void putCharAt(int index, char value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? CHAR_BE : CHAR_LE, offset + index, value);
    }

    private short shortAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? SHORT_BE : SHORT_LE, offset + index);
    }

    private void putShortAt(int index, short value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? SHORT_BE : SHORT_LE, offset + index, value);
    }

    private int intAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? INT_BE : INT_LE, offset + index);
    }

    private void putIntAt(int index, int value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? INT_BE : INT_LE, offset + index, value);
    }

    private long longAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? LONG_BE : LONG_LE, offset + index);
    }

    private void putLongAt(int index, long value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? LONG_BE : LONG_LE, offset + index, value);
    }

    private float floatAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? FLOAT_BE : FLOAT_LE, offset + index);
    }

    private void putFloatAt(int index, float value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? FLOAT_BE : FLOAT_LE, offset + index, value);
    }

    private double doubleAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? DOUBLE_BE : DOUBLE_LE, offset + index);
    }

    private void putDoubleAt(int index, double value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? DOUBLE_BE : DOUBLE_LE, offset + index, value);
    }
}
