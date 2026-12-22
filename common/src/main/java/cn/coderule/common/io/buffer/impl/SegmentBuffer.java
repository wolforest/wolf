package cn.coderule.common.io.buffer.impl;

import cn.coderule.common.io.buffer.Buffer;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.BufferType;
import cn.coderule.common.io.buffer.pool.SegmentPool;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * plan-2 standalone implementation: a native MemorySegment carries the content, every accessor
 * and every bulk copy goes through the foreign memory API; no ByteBuffer view is kept along.
 *
 * <p>The segment of the buffer is its window: index 0 is the first byte of the window, the size
 * of the segment is its capacity, and a view is a slice of the segment. The read-only state is
 * the segment's own.
 *
 * <p>A {@link BufferPool}, such as {@link SegmentPool}, lends fixed size cells out as buffers:
 * acquiring one wraps a free cell, and closing it returns the cell to the pool. The content of a
 * pooled buffer is the residue of its previous use, not zeroed.
 */
public final class SegmentBuffer implements Buffer {

    /** CAS handle of the closed flag: the close protocol without a monitor */
    private static final VarHandle CLOSED;
    static {
        try {
            CLOSED = MethodHandles.lookup().findVarHandle(
                SegmentBuffer.class,
                "closed",
                boolean.class
            );
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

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


    final MemorySegment segment;
    /** the arena that keeps the segment alive; only set on the buffer that allocated it */
    private final Arena arena;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    private final BufferPool pool;
    /**
     * the buffer that controls the lifetime of the storage: this buffer when it owns the storage
     * or was lent by a pool, the controller when it is a view, null when the storage is foreign.
     */
    private final SegmentBuffer root;
    private volatile boolean closed;
    private ByteOrder order = ByteOrder.BIG_ENDIAN;
    private int position;
    private int limit;
    /** the window as a ByteBuffer, created on first use; shared by the copy paths */
    private ByteBuffer copyBuffer;

    /** storage of the caller: allocated inside the arena (owner), or lent by a pool */
    private SegmentBuffer(MemorySegment segment, Arena arena, BufferPool pool) {
        this.segment = segment;
        this.arena = arena;
        this.pool = pool;
        // the owner and the pooled wrapper control the lifetime of the storage, so they point
        // root at themselves; the storage of a view is controlled by the creator
        this.root = arena != null || pool != null ? this : null;
        this.limit = (int) segment.byteSize();
    }

    /** a view over a slice of a controller segment; created through {@link #newView} */
    private SegmentBuffer(MemorySegment window, SegmentBuffer root) {
        this.segment = window;
        this.arena = null;
        this.pool = null;
        this.root = root;
        this.limit = (int) window.byteSize();
    }

    /**
     * creates zeroed native storage of the size, and owns it. The arena is confined: the storage
     * is touched only from the creating thread, its views as well. Readers on other threads take
     * a pooled buffer, whose cells live in a shared arena, or another storage type.
     */
    public static Buffer allocate(int size) {
        if (size < 0) {
            throw new IllegalArgumentException("negative size: " + size);
        }
        Arena arena = Arena.ofConfined();
        return new SegmentBuffer(arena.allocate(size), arena, null);
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell. For the pool implementations */
    public static Buffer pooled(MemorySegment cell, BufferPool pool) {
        return new SegmentBuffer(cell, null, pool);
    }

    @Override
    public BufferType type() {
        return BufferType.SEGMENT;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return (int) segment.byteSize();
    }

    @Override
    public boolean isDirect() {
        return true;
    }

    @Override
    public boolean isReadOnly() {
        return segment.isReadOnly();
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
        if (newLimit < 0 || newLimit > capacity()) {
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
        limit = capacity();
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
        return segment.get(ValueLayout.JAVA_BYTE, index);
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        segment.set(ValueLayout.JAVA_BYTE, index, value);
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
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        int index = next(length);
        MemorySegment.copy(segment, index, MemorySegment.ofArray(dst), dstOffset, length);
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
        if (dst.isReadOnly()) {
            throw new ReadOnlyBufferException();
        }
        copyInto(MemorySegment.ofBuffer(dst), segment.asSlice(position, length));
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
        MemorySegment.copy(MemorySegment.ofArray(src), srcOffset, segment, index, length);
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
        // through the view of the window: the JDK absolute bulk put is memmove-safe, so even
        // a src that shares this storage is copied correctly
        copyView().put(position, src, src.position(), length);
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
        if (src instanceof SegmentBuffer source) {
            source.ensureOpenForCopies();
            // same storage fast path; the helper routes a shared, overlapping range
            // through a temporary, so the copy is a single bulk move either way
            copyInto(segment.asSlice(position, length), source.segment.asSlice(source.position, length));
            position += length;
            source.position += length;
            return this;

            // cross-type: the source window as a foreign-memory segment, one memcpy, no
            // temporary array; a composite ByteBuf has no single view and goes through one
        } else {
            MemorySegment sourceSegment;
            try {
                sourceSegment = src.asSegment().asSlice(src.position(), length);
            } catch (UnsupportedOperationException e) {
                byte[] tmp = new byte[length];
                // absolute read: the shared advance below moves the source position once
                src.get(src.position(), tmp, 0, length);
                sourceSegment = MemorySegment.ofArray(tmp);
            }
            copyInto(segment.asSlice(position, length), sourceSegment);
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
        return segment.get(ValueLayout.JAVA_BYTE, index);
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        segment.set(ValueLayout.JAVA_BYTE, index, value);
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
        Objects.checkFromIndexSize(dstOffset, length, dst.length);
        MemorySegment.copy(segment, index, MemorySegment.ofArray(dst), dstOffset, length);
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
        if (dst.isReadOnly()) {
            throw new ReadOnlyBufferException();
        }
        // the dstIndex is absolute within the buffer: view the whole [0, limit) and slice it
        ByteBuffer full = dst.duplicate();
        full.position(0);
        full.limit(dst.limit());
        copyInto(MemorySegment.ofBuffer(full).asSlice(dstIndex, length), segment.asSlice(index, length));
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
        MemorySegment.copy(MemorySegment.ofArray(src), srcOffset, segment, index, length);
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
        // the srcIndex is absolute within the buffer: view the whole [0, limit) and slice it;
        // the JDK absolute bulk put is memmove-safe, so a shared storage is copied correctly
        copyView().put(index, src, srcIndex, length);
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
        if (src instanceof SegmentBuffer source) {
            source.ensureOpenForCopies();
            // same storage fast path; the helper routes a shared, overlapping range
            // through a temporary, so the copy is a single bulk move either way
            copyInto(segment.asSlice(index, length), source.segment.asSlice(srcIndex, length));
            return this;
        }
        // cross-type: the source window as a foreign-memory segment, one memcpy, no
        // temporary array; a composite ByteBuf has no single view and goes through one
        MemorySegment sourceSegment;
        try {
            sourceSegment = src.asSegment().asSlice(srcIndex, length);
        } catch (UnsupportedOperationException e) {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            sourceSegment = MemorySegment.ofArray(tmp);
        }
        copyInto(segment.asSlice(index, length), sourceSegment);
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
        return newView(segment.asSlice(index, length));
    }

    @Override
    public Buffer duplicate() {
        ensureOpen();
        SegmentBuffer duplicate = newView(segment);
        duplicate.position = position;
        duplicate.limit = limit;
        return duplicate;
    }

    @Override
    public Buffer asReadOnly() {
        ensureOpen();
        if (segment.isReadOnly()) {
            return this;
        }
        // the view over the read-only window shares the cursors of this buffer, like duplicate()
        SegmentBuffer readOnly = newView(segment.asReadOnly());
        readOnly.position = position;
        readOnly.limit = limit;
        return readOnly;
    }

    /** a view over an already sliced window; it shares the order of this buffer */
    private SegmentBuffer newView(MemorySegment window) {
        SegmentBuffer view = new SegmentBuffer(window, root);
        view.order = order;
        return view;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        ByteBuffer view = segment.asByteBuffer();
        view.order(order);
        return segment.isReadOnly() ? view.asReadOnlyBuffer() : view;
    }

    /**
     * the ByteBuffer view over the whole window, created on first use and shared by the copy
     * paths; the public view is created fresh on every call
     */
    ByteBuffer copyView() {
        ensureOpen();
        ByteBuffer view = copyBuffer;
        if (view == null) {
            view = segment.asByteBuffer();
            copyBuffer = view;
        }
        return view;
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        return segment;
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
        copy.segment.asSlice(0, length).copyFrom(segment.asSlice(index, length));
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        return segment.asSlice(position, limit - position).toArray(ValueLayout.JAVA_BYTE);
    }

    // ---- order ----

    @Override
    public ByteOrder order() {
        return order;
    }

    @Override
    public Buffer order(ByteOrder order) {
        ensureOpen();
        this.order = Objects.requireNonNull(order, "order");
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // even from a buffer into itself: one view of the window, and the JDK absolute
            // bulk put over it is memmove-safe
            ByteBuffer self = copyView();
            self.put(0, self.duplicate(), position, length);
        }
        position = length;
        limit = capacity();
        return this;
    }

    @Override
    public Buffer zero() {
        ensureWritable();
        segment.fill((byte) 0);
        return this;
    }

    @Override
    public void close() {
        // CAS protocol: the first closer wins, every later close is a no-op, no monitor
        if (closed || !(boolean) CLOSED.compareAndSet(this, false, true)) {
            return;
        }
        // a view owns no storage: its controller frees it
        if (root != this) {
            return;
        }

        // this buffer controls the storage: a pooled one returns its cell, an owned one frees
        // its arena
        if (pool != null) {
            returnToPool();
        } else if (arena != null) {
            arena.close();
        }
    }

    /** returns the cell of a pooled buffer, unless a manual recycle claimed the return first */
    private void returnToPool() {
        // a manual recycle claimed the return already: closing now only marks it unusable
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
    public MemorySegment pooledCell() {
        return pool != null ? segment : null;
    }

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", capacity=" + (int) segment.byteSize()
            + ", position=" + position + ", limit=" + limit
            + (segment.isReadOnly() ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    /**
     * copies src into dst through the FFM bulk copy. The two may share native storage
     * (duplicate views, compact): copyFrom does not handle overlap, so a shared range goes
     * through a temporary array instead. A heap segment never overlaps the native storage.
     */
    private static void copyInto(MemorySegment dst, MemorySegment src) {
        if (src.isNative() && dst.isNative()
                && dst.address() < src.address() + src.byteSize()
                && src.address() < dst.address() + dst.byteSize()) {
            byte[] tmp = new byte[(int) src.byteSize()];
            MemorySegment.ofArray(tmp).copyFrom(src);
            dst.copyFrom(MemorySegment.ofArray(tmp));
            return;
        }
        dst.copyFrom(src);
    }

    void ensureOpenForCopies() {
        ensureOpen();
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Buffer is closed");
        }
        // a controller points root at itself; a view watches the controller of the storage
        SegmentBuffer controller = root;
        if (controller != null && controller != this) {
            controller.ensureOpen();
        }
    }

    private void ensureWritable() {
        ensureOpen();
        if (segment.isReadOnly()) {
            throw new ReadOnlyBufferException();
        }
    }

    private void checkIndex(int index, int bytes) {
        int capacity = (int) segment.byteSize();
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
        return segment.get(order == ByteOrder.BIG_ENDIAN ? CHAR_BE : CHAR_LE, index);
    }

    private void putCharAt(int index, char value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? CHAR_BE : CHAR_LE, index, value);
    }

    private short shortAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? SHORT_BE : SHORT_LE, index);
    }

    private void putShortAt(int index, short value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? SHORT_BE : SHORT_LE, index, value);
    }

    private int intAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? INT_BE : INT_LE, index);
    }

    private void putIntAt(int index, int value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? INT_BE : INT_LE, index, value);
    }

    private long longAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? LONG_BE : LONG_LE, index);
    }

    private void putLongAt(int index, long value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? LONG_BE : LONG_LE, index, value);
    }

    private float floatAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? FLOAT_BE : FLOAT_LE, index);
    }

    private void putFloatAt(int index, float value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? FLOAT_BE : FLOAT_LE, index, value);
    }

    private double doubleAt(int index) {
        return segment.get(order == ByteOrder.BIG_ENDIAN ? DOUBLE_BE : DOUBLE_LE, index);
    }

    private void putDoubleAt(int index, double value) {
        segment.set(order == ByteOrder.BIG_ENDIAN ? DOUBLE_BE : DOUBLE_LE, index, value);
    }
}
