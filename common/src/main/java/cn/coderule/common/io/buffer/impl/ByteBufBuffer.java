package cn.coderule.common.io.buffer.impl;

import cn.coderule.common.io.buffer.Buffer;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.BufferType;
import cn.coderule.common.io.buffer.pool.ByteBufPool;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.foreign.MemorySegment;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.Objects;

/**
 * plan-2 standalone implementation: a Netty ByteBuf carries the content, the accessors go through
 * the ByteBuf's own methods, in both byte orders. Nothing is refused for being composite: only the
 * views that need a single ByteBuffer, {@link #asByteBuffer()} and {@link #asSegment()}, are.
 *
 * <p>The ByteBuf of the buffer is its window: index 0 is the first byte of the window, the
 * capacity is the ByteBuf's own, and a view is a slice of the ByteBuf. The read-only state is the
 * ByteBuf's own.
 *
 * <p>A {@link BufferPool}, such as {@link ByteBufPool}, lends fixed size cells out as buffers:
 * acquiring one wraps a free cell, and closing it returns the cell to the pool. The content of a
 * pooled buffer is the residue of its previous use, not zeroed.
 */
public final class ByteBufBuffer implements Buffer {

    /** CAS handle of the closed flag: the close protocol without a monitor */
    private static final VarHandle CLOSED;

    static {
        try {
            CLOSED = MethodHandles.lookup().findVarHandle(ByteBufBuffer.class, "closed", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    final ByteBuf byteBuf;
    /** the pool a cell of this buffer goes back to on close; null unless the pool lent it out */
    private final BufferPool pool;
    /**
     * the buffer that controls the lifetime of the storage: this buffer when it owns the storage
     * or was lent by a pool, the controller when it is a view, null when the storage is foreign.
     */
    private final ByteBufBuffer root;
    private volatile boolean closed;
    private ByteOrder order = ByteOrder.BIG_ENDIAN;
    private int position;
    private int limit;
    /** the single ByteBuffer view of the storage, created on first use; a composite keeps none */
    private ByteBuffer nioView;

    /** storage of the caller: foreign, or lent by a pool */
    ByteBufBuffer(ByteBuf byteBuf, BufferPool pool) {
        this.byteBuf = byteBuf;
        this.pool = pool;
        // the pooled wrapper controls the lifetime of the storage, so it points root at itself;
        // a buffer over foreign storage points it nowhere
        this.root = pool != null ? this : null;
        this.limit = byteBuf.capacity();
    }

    /** a buffer over the ByteBuf it owns: closing it releases the ByteBuf */
    private ByteBufBuffer(ByteBuf owned) {
        this.byteBuf = owned;
        this.pool = null;
        this.root = this;
        this.limit = owned.capacity();
    }

    /** a view over a slice of a source ByteBuf; created through {@link #newView} */
    private ByteBufBuffer(ByteBuf view, ByteBufBuffer root, BufferPool pool) {
        this.byteBuf = view;
        this.pool = pool;
        this.root = root;
        this.limit = view.capacity();
    }

    /**
     * Creates a view of this buffer: the slice is the window of the view, so that its indexes
     * start at zero, and it inherits the byte order and the read-only state of this buffer. A
     * view never owns the storage; it watches {@code root} so that access after the storage
     * closed fails instead of reaching a ByteBuf that was returned to a pool.
     */
    private ByteBufBuffer newView(int index, int length, BufferPool pool) {
        ByteBufBuffer view = new ByteBufBuffer(byteBuf.slice(index, length), root, pool);
        view.order = order;
        return view;
    }

    /** a buffer over a cell of the pool; it owns nothing, closing it returns the cell. For the pool implementations */
    public static Buffer pooled(ByteBuf cell, BufferPool pool) {
        return new ByteBufBuffer(cell, pool);
    }

    /**
     * creates zeroed direct storage of the size, and owns it. The memory comes from the
     * unpooled allocator of Netty at the exact capacity, and is zeroed explicitly, so the
     * content never carries the residue of a previous use.
     */
    public static Buffer allocate(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("negative capacity: " + capacity);
        }
        ByteBuf buf = ALLOCATOR.directBuffer(capacity);
        buf.setZero(0, buf.capacity());
        return new ByteBufBuffer(buf);
    }

    /** the allocator of the {@link #allocate} owner buffers: the unpooled allocator of Netty */
    private static final ByteBufAllocator ALLOCATOR = UnpooledByteBufAllocator.DEFAULT;

    /**
     * What the ByteBuf holds, over its whole capacity. The buffer does not own the ByteBuf:
     * closing it frees nothing, not even its reference count. A composite ByteBuf is wrapped
     * as-is; only the single-ByteBuffer views (asByteBuffer and asSegment) are unavailable.
     */
    public static Buffer wrap(ByteBuf byteBuf) {
        Objects.requireNonNull(byteBuf, "byteBuf");
        return new ByteBufBuffer(byteBuf, null);
    }

    /** the ByteBuf this buffer reads and writes, whatever its reference count is */
    public ByteBuf byteBuf() {
        return byteBuf;
    }

    @Override
    public BufferType type() {
        return BufferType.BYTEBUF;
    }

    @Override
    public int capacity() {
        ensureOpen();
        return byteBuf.capacity();
    }

    @Override
    public boolean isDirect() {
        return byteBuf.isDirect();
    }

    @Override
    public boolean isReadOnly() {
        return byteBuf.isReadOnly();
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
        if (newLimit < 0 || newLimit > byteBuf.capacity()) {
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
        limit = byteBuf.capacity();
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
        return byteBuf.getByte(index);
    }

    @Override
    public Buffer put(byte value) {
        int index = nextWritable(1);
        byteBuf.setByte(index, value);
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
        byteBuf.getBytes(index, dst, dstOffset, length);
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
        ByteBuffer target = dst.duplicate();
        target.limit(dst.position() + length);
        byteBuf.getBytes(position, target);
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
        byteBuf.setBytes(index, src, srcOffset, length);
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
        byteBuf.setBytes(position, src);
        position += length;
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
            case ByteBufBuffer source -> {
                source.ensureOpenForCopies();
                // fast path: ByteBuf to ByteBuf, also when the ranges overlap
                source.byteBuf.getBytes(source.position, byteBuf, position, length);
                position += length;
                source.position += length;
                return this;
            }

            // cross-type: one memcpy, no temporary array; the source windows are zero based, and
            // netty reads a ByteBuffer from its position
            case DirectByteBuffer source -> {
                source.ensureOpenForCopies();
                byteBuf.setBytes(position, window(source.bb, src.position(), length));
            }
            case HeapByteBuffer source -> {
                source.ensureOpenForCopies();
                byteBuf.setBytes(position, window(source.bb, src.position(), length));
            }
            case SegmentBuffer source -> byteBuf.setBytes(position, window(source.copyView(), src.position(), length));
            default -> {
                byte[] tmp = new byte[length];
                // absolute read: the shared advance below moves the source position once
                src.get(src.position(), tmp, 0, length);
                byteBuf.setBytes(position, tmp, 0, length);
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
        return byteBuf.getByte(index);
    }

    @Override
    public Buffer put(int index, byte value) {
        ensureWritable();
        checkIndex(index, 1);
        byteBuf.setByte(index, value);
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
        byteBuf.getBytes(index, dst, dstOffset, length);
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
        ByteBuffer target = dst.duplicate();
        target.limit(dstIndex + length).position(dstIndex);
        byteBuf.getBytes(index, target);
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
        byteBuf.setBytes(index, src, srcOffset, length);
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
        ByteBuffer source = src.duplicate();
        source.limit(srcIndex + length).position(srcIndex);
        byteBuf.setBytes(index, source);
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
        if (src instanceof ByteBufBuffer source) {
            source.ensureOpenForCopies();
            // fast path: ByteBuf to ByteBuf, also when the ranges overlap
            source.byteBuf.getBytes(srcIndex, byteBuf, index, length);
            return this;
        }
        // cross-type: one memcpy, no temporary array; the source windows are zero based, and
        // netty reads a ByteBuffer from its position
        if (src instanceof DirectByteBuffer source) {
            source.ensureOpenForCopies();
            byteBuf.setBytes(index, window(source.bb, srcIndex, length));
        } else if (src instanceof HeapByteBuffer source) {
            source.ensureOpenForCopies();
            byteBuf.setBytes(index, window(source.bb, srcIndex, length));
        } else if (src instanceof SegmentBuffer source) {
            byteBuf.setBytes(index, window(source.copyView(), srcIndex, length));
        } else {
            byte[] tmp = new byte[length];
            src.get(srcIndex, tmp, 0, length);
            byteBuf.setBytes(index, tmp, 0, length);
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
        ByteBufBuffer duplicate = newView(0, byteBuf.capacity(), null);
        duplicate.position = position;
        duplicate.limit = limit;
        return duplicate;
    }

    @Override
    public Buffer asReadOnly() {
        ensureOpen();
        if (byteBuf.isReadOnly()) {
            return this;
        }
        // wrapping the storage makes the view read-only, which is the only state this buffer lacks
        ByteBufBuffer readOnly = new ByteBufBuffer(byteBuf.asReadOnly(), root, null);
        readOnly.order = order;
        readOnly.position = position;
        readOnly.limit = limit;
        return readOnly;
    }

    @Override
    public ByteBuffer asByteBuffer() {
        ensureOpen();
        // netty hands a read-only ByteBuffer over for a read-only ByteBuf
        return nioBuffer().order(order);
    }

    @Override
    public MemorySegment asSegment() {
        ensureOpen();
        // the segment of a read-only ByteBuffer is read-only
        return MemorySegment.ofBuffer(nioBuffer());
    }

    /** a ByteBuffer view of the window; only a ByteBuf with a single nio buffer has one */
    ByteBuffer nioBuffer() {
        if (byteBuf.nioBufferCount() != 1) {
            throw new UnsupportedOperationException(
                "a composite ByteBuf has no single ByteBuffer view: " + byteBuf.nioBufferCount());
        }
        // the runtime hands the content over at the position, whatever its capacity is: slice it to 0
        return byteBuf.nioBuffer(0, byteBuf.capacity()).slice();
    }

    /** the single ByteBuffer view, or null for a composite ByteBuf; for the cross-type copies */
    ByteBuffer nioBufferOrNull() {
        if (byteBuf.nioBufferCount() != 1) {
            return null;
        }
        ByteBuffer view = nioView;
        if (view == null) {
            view = nioBuffer();
            // a composite may add a component behind the wrapper's back: only a single
            // ByteBuf keeps its view for good
            if (!(byteBuf instanceof CompositeByteBuf)) {
                nioView = view;
            }
        }
        return view;
    }

    /** a positioned duplicate of a window, for the netty copy calls that read from a position */
    private static ByteBuffer window(ByteBuffer source, int index, int length) {
        // check the range up front, so that a bad source window fails like the other copies
        Objects.checkFromIndexSize(index, length, source.limit());
        ByteBuffer view = source.duplicate();
        view.position(index).limit(index + length);
        return view;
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
        ByteBufBuffer copy = new ByteBufBuffer(Unpooled.directBuffer(length));
        copy.order = order;
        byteBuf.getBytes(index, copy.byteBuf, 0, length);
        return copy;
    }

    @Override
    public byte[] toArray() {
        ensureOpen();
        byte[] result = new byte[limit - position];
        byteBuf.getBytes(position, result, 0, result.length);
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
        this.order = Objects.requireNonNull(order, "order");
        return this;
    }

    // ---- misc ----

    @Override
    public Buffer compact() {
        ensureWritable();
        int length = limit - position;
        if (position > 0 && length > 0) {
            // even from a buffer into itself, as if through a temporary
            byteBuf.setBytes(0, byteBuf, position, length);
        }
        position = length;
        limit = byteBuf.capacity();
        return this;
    }

    @Override
    public Buffer zero() {
        ensureWritable();
        byteBuf.setZero(0, byteBuf.capacity());
        return this;
    }

    @Override
    public void close() {
        // CAS protocol: the first closer wins, every later close is a no-op, no monitor
        if (closed || !(boolean) CLOSED.compareAndSet(this, false, true)) {
            return;
        }
        // a view owns no storage: its controller releases it
        if (root != this) {
            return;
        }
        // this buffer controls the storage: a pooled one returns its cell, an owned one releases
        // its ByteBuf
        if (pool != null) {
            returnToPool();
        } else {
            byteBuf.release();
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

    @Override
    public String toString() {
        return "Buffer[type=" + type() + ", capacity=" + byteBuf.capacity()
            + ", position=" + position + ", limit=" + limit
            + (byteBuf.isReadOnly() ? ", read-only" : "") + (closed ? ", closed" : "") + "]";
    }

    void ensureOpenForCopies() {
        ensureOpen();
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Buffer is closed");
        }
        // a controller points root at itself; a view watches the controller of the storage
        ByteBufBuffer controller = root;
        if (controller != null && controller != this) {
            controller.ensureOpen();
        }
    }

    private void ensureWritable() {
        ensureOpen();
        if (byteBuf.isReadOnly()) {
            throw new ReadOnlyBufferException();
        }
    }

    private void checkIndex(int index, int bytes) {
        int capacity = byteBuf.capacity();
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

    // ---- the byte order, through the ByteBuf's own LE variants ----

    private char charAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getChar(index) : (char) byteBuf.getShortLE(index);
    }

    private void putCharAt(int index, char value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setChar(index, value);
        } else {
            byteBuf.setShortLE(index, (short) value);
        }
    }

    private short shortAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getShort(index) : byteBuf.getShortLE(index);
    }

    private void putShortAt(int index, short value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setShort(index, value);
        } else {
            byteBuf.setShortLE(index, value);
        }
    }

    private int intAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getInt(index) : byteBuf.getIntLE(index);
    }

    private void putIntAt(int index, int value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setInt(index, value);
        } else {
            byteBuf.setIntLE(index, value);
        }
    }

    private long longAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getLong(index) : byteBuf.getLongLE(index);
    }

    private void putLongAt(int index, long value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setLong(index, value);
        } else {
            byteBuf.setLongLE(index, value);
        }
    }

    private float floatAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getFloat(index) : byteBuf.getFloatLE(index);
    }

    private void putFloatAt(int index, float value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setFloat(index, value);
        } else {
            byteBuf.setFloatLE(index, value);
        }
    }

    private double doubleAt(int index) {
        return order == ByteOrder.BIG_ENDIAN ? byteBuf.getDouble(index) : byteBuf.getDoubleLE(index);
    }

    private void putDoubleAt(int index, double value) {
        if (order == ByteOrder.BIG_ENDIAN) {
            byteBuf.setDouble(index, value);
        } else {
            byteBuf.setDoubleLE(index, value);
        }
    }
}
