package cn.coderule.common.lang.io.buffer;

import cn.coderule.common.util.lang.ByteUtil;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * A pool of fixed size direct cells that {@link DirectByteBuffer} is handed out over.
 *
 * <p>The pool owns one {@code ByteBuffer} per cell for its whole lifetime: they are allocated
 * once, lent out and returned, and only {@link #close()} releases them, as far as the runtime
 * allows it. Where the pool of Netty is a global singleton whose memory comes and goes with the
 * reference count, this pool has an explicit life of its own, a leak ledger, and cells of one
 * fixed size.
 *
 * <p>The pool fails fast: acquiring from a closed pool throws, and a pool with cells still out
 * refuses to close, so that a lost cell is seen instead of quietly leaked.
 */
public final class DirectPool implements BufferPool {

    /** a block of zeros, for the recycle to hand out in chunks instead of byte by byte */
    private static final byte[] ZEROS = new byte[4096];

    /** the free cells, as a stack so that the most recently returned cell is handed out first */
    private final ArrayDeque<ByteBuffer> free;
    /** the buffers that are out, mapped to their cell, compared by identity so that a cell is never counted twice */
    private final Map<Buffer, ByteBuffer> outstanding = new IdentityHashMap<>();
    /** whether acquire grows over storage of its own when no cell is free, instead of failing */
    private final boolean grow;
    /** whether recycle writes 0 over the cell, so that the residue never reaches the next borrower */
    private final boolean zeroOnRecycle;
    private final int cellSize;
    private boolean closed;

    /** the same as {@code DirectPool(cells, cellSize, true, false)} */
    public DirectPool(int cells, int cellSize) {
        this(cells, cellSize, true, false);
    }

    /** the same as {@code DirectPool(cells, cellSize, grow, false)} */
    public DirectPool(int cells, int cellSize, boolean grow) {
        this(cells, cellSize, grow, false);
    }

    /**
     * @param cells         how many cells the pool has
     * @param cellSize      the size of every cell, in bytes
     * @param grow          what acquire does when no cell is free: true hands out a buffer over
     *                      storage of its own, whose close releases it; false throws
     * @param zeroOnRecycle true writes 0 over a cell when it comes back, so that the residue of
     *                      the work with it never reaches the next borrower
     */
    public DirectPool(int cells, int cellSize, boolean grow, boolean zeroOnRecycle) {
        if (cells <= 0) {
            throw new IllegalArgumentException("cells must be positive: " + cells);
        }
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive: " + cellSize);
        }
        this.cellSize = cellSize;
        this.grow = grow;
        this.zeroOnRecycle = zeroOnRecycle;
        this.free = new ArrayDeque<>(cells);
        for (int i = 0; i < cells; i++) {
            free.push(ByteBuffer.allocateDirect(cellSize));
        }
    }

    @Override
    public int cellSize() {
        return cellSize;
    }

    /**
     * Wraps a free cell into a buffer over the whole cell: position 0, limit the cell size,
     * writable, big-endian. The content is the residue of its previous use. When no cell is
     * free, the pool grows by default: the buffer is created over storage of its own, and
     * closing it releases that storage. A pool that does not grow throws instead.
     *
     * @throws IllegalStateException if the pool is closed or, without growing, no cell is free
     */
    @Override
    public Buffer acquire() {
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            ByteBuffer cell = free.poll();
            if (cell != null) {
                Buffer buffer = DirectByteBuffer.pooled(cell, this);
                outstanding.put(buffer, cell);
                return buffer;
            }
            if (!grow) {
                throw new IllegalStateException("pool exhausted: all " + outstanding.size() + " cells are out");
            }
        }
        // no cell free: the pool grows, over storage that only the buffer itself owns
        return new DirectByteBuffer(ByteBuffer.allocateDirect(cellSize), 0, cellSize, false, true, null);
    }

    @Override
    public void recycle(Buffer buffer) {
        if (!(buffer instanceof DirectByteBuffer borrowed) || borrowed.pool != this) {
            throw new IllegalArgumentException("the buffer was not lent by this pool");
        }
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            // a cell that is not out, or that came back already, is refused instead of handed out twice
            ByteBuffer cell = outstanding.remove(buffer);
            if (cell == null) {
                throw new IllegalArgumentException("the buffer was returned already");
            }
            if (zeroOnRecycle) {
                int index = 0;
                int remaining = cellSize;
                while (remaining > 0) {
                    int chunk = Math.min(remaining, ZEROS.length);
                    cell.put(index, ZEROS, 0, chunk);
                    index += chunk;
                    remaining -= chunk;
                }
            }
            free.push(cell);
        }
    }

    /**
     * Releases every free cell, as far as the runtime allows it. The JDK has no public API for
     * releasing a direct ByteBuffer, and from JDK 25 on the helper refuses: there the Cleaner of
     * the JVM frees the cell once it is unreachable.
     *
     * @throws IllegalStateException if cells are still out; return them and close again
     */
    @Override
    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            if (!outstanding.isEmpty()) {
                throw new IllegalStateException(outstanding.size() + " cells are still out; return them before closing the pool");
            }
            closed = true;
        }
        ByteBuffer cell;
        while ((cell = free.poll()) != null) {
            try {
                ByteUtil.cleanBuffer(cell);
            } catch (UnsupportedOperationException e) {
                // nothing to do: the cell stays reachable through this pool until both are collected
            }
        }
    }

}
