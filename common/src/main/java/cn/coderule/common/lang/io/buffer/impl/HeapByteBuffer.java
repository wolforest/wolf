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
 * plan-2 standalone implementation: a heap byte array carries the content, every accessor goes
 * through the array directly and the byte order is assembled by hand.
 */
public final class HeapByteBuffer implements Buffer {

    final byte[] array;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    final BufferPool pool;
    final int offset;
    private final int capacity;
    private final boolean readOnly;
    /** true only for the buffer that was created around a fresh array */
    private final boolean owner;
    /** the buffer that owns the storage; null when this buffer is the owner or the storage is foreign */
    private final HeapByteBuffer root;
    private volatile boolean closed;
    private ByteOrder order = ByteOrder.BIG_ENDIAN;
    private int position;
    private int limit;

    HeapByteBuffer(byte[] array, int offset, int capacity, boolean readOnly, boolean owner) {
        this(array, offset, capacity, readOnly, owner, null, null);
    }

    HeapByteBuffer(byte[] array, int offset, int capacity, boolean readOnly, boolean owner, HeapByteBuffer root, BufferPool pool) {
        this.array = array;
        this.pool = pool;
        this.offset = offset;
        this.capacity = capacity;
        this.readOnly = readOnly;
        this.owner = owner;
        this.root = root;
        this.limit = capacity;
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell. For the pool implementations */
    public static Buffer pooled(byte[] cell, BufferPool pool) {
        return new HeapByteBuffer(cell, 0, cell.length, false, false, null, pool);
    }

    /** creates zeroed heap storage of the size, and owns it */
    public static Buffer allocate(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        return new HeapByteBuffer(new byte[capacity], 0, capacity, false, true, null, null);
    }

    /**
     * length bytes of the array from offset. The buffer does not own the array: closing it frees
     * nothing.
     */
    public static Buffer wrap(byte[] array, int offset, int length) {
        Objects.requireNonNull(array, "array");
        Objects.checkFromIndexSize(offset, length, array.length);
        return new HeapByteBuffer(array, offset, length, false, false, null, null);
    }

    /**
     * The heap content of the buffer, from its position to its limit. Only for a buffer with an
     * array, see {@code hasArray}.
     */
    public static Buffer wrap(ByteBuffer buffer) {
        Objects.requireNonNull(buffer, "buffer");
        int offset = buffer.arrayOffset() + buffer.position();
        return new HeapByteBuffer(buffer.array(), offset, buffer.remaining(), false, false, null, null);
    }

    @Override
    public BufferType type() {
        return BufferType.ARRAY;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return capacity;
    }

    @Override
    public boolean isDirect() {
        return false;
    }

    @Override
    public boolean isReadOnly() {
        return readOnly;
    }

    @Override
    public boolean hasArray() {
        return !readOnly;
    }

    @Override
    public byte[] array() {
        ensureOpen();
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
        return array;
    }

    @Override
    public int arrayOffset() {
        ensureOpen();
        if (readOnly) {
            throw new ReadOnlyBufferException();
        }
        return offset;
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
        return array[offset + index];
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        array[offset + index] = value;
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
        System.arraycopy(array, offset + index, dst, dstOffset, length);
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
        dst.put(dst.position(), array, offset + position, length);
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
        System.arraycopy(src, srcOffset, array, offset + index, length);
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
        src.get(src.position(), array, offset + position, length);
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
        if (src instanceof HeapByteBuffer source) {
            source.ensureOpenForCopies();
            // fast path: array to array
            System.arraycopy(source.array, source.offset + source.position, array, offset + position, length);
            position += length;
            source.position += length;
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof DirectByteBuffer source) {
            source.bb.get(source.offset + src.position(), array, offset + position, length);
        } else if (src instanceof SegmentBuffer source) {
            source.nio().get(source.offset + src.position(), array, offset + position, length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            source.nioBufferOrNull().get(src.position(), array, offset + position, length);
        } else {
            byte[] tmp = new byte[length];
            src.get(tmp);
            System.arraycopy(tmp, 0, array, offset + position, length);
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
        return array[offset + index];
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        array[offset + index] = value;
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
        System.arraycopy(array, offset + index, dst, dstOffset, length);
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
        dst.put(dstIndex, array, offset + index, length);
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
        System.arraycopy(src, srcOffset, array, offset + index, length);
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
        src.get(srcIndex, array, offset + index, length);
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
        if (src instanceof HeapByteBuffer source) {
            source.ensureOpenForCopies();
            // fast path: array to array, also when the ranges overlap, as if through a temporary
            System.arraycopy(source.array, source.offset + srcIndex, array, offset + index, length);
            return this;
        }
        // cross-type: one memcpy through the JDK absolute bulk ops, no temporary array
        if (src instanceof DirectByteBuffer source) {
            source.bb.get(source.offset + srcIndex, array, offset + index, length);
        } else if (src instanceof SegmentBuffer source) {
            source.nio().get(source.offset + srcIndex, array, offset + index, length);
        } else if (src instanceof ByteBufBuffer source && source.nioBufferOrNull() != null) {
            source.nioBufferOrNull().get(srcIndex, array, offset + index, length);
        } else {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            System.arraycopy(tmp, 0, array, offset + index, length);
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
        HeapByteBuffer view = new HeapByteBuffer(array, offset + index, length, readOnly, false, rootOrThis(), null);
        view.order = order;
        return view;
    }

    @Override
    public Buffer duplicate() {
        ensureOpen();
        HeapByteBuffer duplicate = new HeapByteBuffer(array, offset, capacity, readOnly, false, rootOrThis(), null);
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
        HeapByteBuffer view = new HeapByteBuffer(array, offset, capacity, true, false, rootOrThis(), null);
        view.order = order;
        view.position = position;
        view.limit = limit;
        return view;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer slice = ByteBuffer.wrap(array, offset, capacity).slice();
        slice.order(order);
        return readOnly ? slice.asReadOnlyBuffer() : slice;
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        MemorySegment segment = MemorySegment.ofArray(array).asSlice(offset, capacity);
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
        HeapByteBuffer copy = new HeapByteBuffer(new byte[length], 0, length, false, true, null, null);
        copy.order = order;
        System.arraycopy(array, offset + index, copy.array, 0, length);
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        byte[] result = new byte[limit - position];
        System.arraycopy(array, offset + position, result, 0, result.length);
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
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // as if through a temporary, System.arraycopy handles the overlap
            System.arraycopy(array, offset + position, array, offset, length);
        }
        position = length;
        limit = capacity;
        return this;
    }

    @Override
    public Buffer zero() {
        ensureWritable();
        java.util.Arrays.fill(array, offset, offset + capacity, (byte) 0);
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
        }
        // the heap is left to the GC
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
    public byte[] pooledCell() {
        return pool != null ? array : null;
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", offset=" + offset + ", capacity=" + capacity
            + ", position=" + position + ", limit=" + limit
            + (readOnly ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    /** the buffer that controls the lifetime of the storage, for the views to watch */
    private HeapByteBuffer rootOrThis() {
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
        HeapByteBuffer ownerBuffer = root;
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

    // ---- the byte order, assembled by hand ----

    private char charAt(int index) {
        int i = offset + index;
        return order == ByteOrder.BIG_ENDIAN
            ? (char) (((array[i] & 0xFF) << 8) | (array[i + 1] & 0xFF))
            : (char) (((array[i + 1] & 0xFF) << 8) | (array[i] & 0xFF));
    }

    private void putCharAt(int index, char value) {
        int i = offset + index;
        if (order == ByteOrder.BIG_ENDIAN) {
            array[i] = (byte) (value >>> 8);
            array[i + 1] = (byte) value;
        } else {
            array[i] = (byte) value;
            array[i + 1] = (byte) (value >>> 8);
        }
    }

    private short shortAt(int index) {
        int i = offset + index;
        return order == ByteOrder.BIG_ENDIAN
            ? (short) (((array[i] & 0xFF) << 8) | (array[i + 1] & 0xFF))
            : (short) (((array[i + 1] & 0xFF) << 8) | (array[i] & 0xFF));
    }

    private void putShortAt(int index, short value) {
        int i = offset + index;
        if (order == ByteOrder.BIG_ENDIAN) {
            array[i] = (byte) (value >>> 8);
            array[i + 1] = (byte) value;
        } else {
            array[i] = (byte) value;
            array[i + 1] = (byte) (value >>> 8);
        }
    }

    private int intAt(int index) {
        int i = offset + index;
        if (order == ByteOrder.BIG_ENDIAN) {
            return ((array[i] & 0xFF) << 24) | ((array[i + 1] & 0xFF) << 16)
                | ((array[i + 2] & 0xFF) << 8) | (array[i + 3] & 0xFF);
        }
        return ((array[i + 3] & 0xFF) << 24) | ((array[i + 2] & 0xFF) << 16)
            | ((array[i + 1] & 0xFF) << 8) | (array[i] & 0xFF);
    }

    private void putIntAt(int index, int value) {
        int i = offset + index;
        if (order == ByteOrder.BIG_ENDIAN) {
            array[i] = (byte) (value >>> 24);
            array[i + 1] = (byte) (value >>> 16);
            array[i + 2] = (byte) (value >>> 8);
            array[i + 3] = (byte) value;
        } else {
            array[i] = (byte) value;
            array[i + 1] = (byte) (value >>> 8);
            array[i + 2] = (byte) (value >>> 16);
            array[i + 3] = (byte) (value >>> 24);
        }
    }

    private long longAt(int index) {
        int i = offset + index;
        long result = 0;
        if (order == ByteOrder.BIG_ENDIAN) {
            for (int n = 0; n < 8; n++) {
                result = (result << 8) | (array[i + n] & 0xFF);
            }
        } else {
            for (int n = 7; n >= 0; n--) {
                result = (result << 8) | (array[i + n] & 0xFF);
            }
        }
        return result;
    }

    private void putLongAt(int index, long value) {
        int i = offset + index;
        if (order == ByteOrder.BIG_ENDIAN) {
            for (int n = 0; n < 8; n++) {
                array[i + n] = (byte) (value >>> (56 - 8 * n));
            }
        } else {
            for (int n = 0; n < 8; n++) {
                array[i + n] = (byte) (value >>> (8 * n));
            }
        }
    }

    private float floatAt(int index) {
        return Float.intBitsToFloat(intAt(index));
    }

    private void putFloatAt(int index, float value) {
        putIntAt(index, Float.floatToRawIntBits(value));
    }

    private double doubleAt(int index) {
        return Double.longBitsToDouble(longAt(index));
    }

    private void putDoubleAt(int index, double value) {
        putLongAt(index, Double.doubleToRawLongBits(value));
    }
}
