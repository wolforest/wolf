package cn.coderule.common.io.buffer.pool;

import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.impl.HeapByteBuffer;
import java.util.ArrayDeque;

/**
 * A pool of fixed size heap cells that {@link HeapByteBuffer} is handed out over.
 *
 * <p>The pool owns one {@code byte[]} per cell for its whole lifetime: they are allocated once,
 * lent out and returned, and only {@link #close()} lets go of them, leaving the heap to the GC.
 *
 * <p>The pool fails fast: acquiring from a closed pool throws, and a pool with cells still out
 * refuses to close, so that a lost cell is seen instead of quietly leaked.
 */
public final class HeapPool implements BufferPool {

    /** the free cells, as a stack so that the most recently returned cell is handed out first */
    private final ArrayDeque<byte[]> free;
    /** how many cells are out; the leak ledger that {@link #close()} checks */
    private int borrowed;
    /** whether acquire grows over storage of its own when no cell is free, instead of failing */
    private final boolean grow;
    /** whether recycle writes 0 over the cell, so that the residue never reaches the next borrower */
    private final boolean zeroOnRecycle;
    private final int cellSize;
    private boolean closed;

    /** the same as {@code HeapPool(cells, cellSize, true, false)} */
    public HeapPool(int cells, int cellSize) {
        this(cells, cellSize, true, false);
    }

    /** the same as {@code HeapPool(cells, cellSize, grow, false)} */
    public HeapPool(int cells, int cellSize, boolean grow) {
        this(cells, cellSize, grow, false);
    }

    /**
     * @param cells         how many cells the pool has
     * @param cellSize      the size of every cell, in bytes
     * @param grow          what acquire does when no cell is free: true hands out a buffer over
     *                      storage of its own, whose close leaves it to the GC; false throws
     * @param zeroOnRecycle true writes 0 over a cell when it comes back, so that the residue of
     *                      the work with it never reaches the next borrower
     */
    public HeapPool(int cells, int cellSize, boolean grow, boolean zeroOnRecycle) {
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
            free.push(new byte[cellSize]);
        }
    }

    @Override
    public int cellSize() {
        return cellSize;
    }

    /**
     * Wraps a free cell into a buffer over the whole cell: position 0, limit the cell size,
     * writable, big-endian. The content is the residue of its previous use, unless the pool was
     * built with {@code zeroOnRecycle}, which clears the cell on its way back. When no cell is
     * free, the pool grows by default: the buffer is created over fresh, zeroed storage of its
     * own, and closing it leaves that storage to the GC. A pool that does not grow throws
     * instead.
     *
     * @throws IllegalStateException if the pool is closed or, without growing, no cell is free
     */
    @Override
    public Buffer acquire() {
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            byte[] cell = free.poll();
            if (cell != null) {
                borrowed++;
                return HeapByteBuffer.pooled(cell, this);
            }
            if (!grow) {
                throw new IllegalStateException("pool exhausted: all " + borrowed + " cells are out");
            }
        }
        // no cell free: the pool grows, over storage that only the buffer itself owns
        return HeapByteBuffer.allocate(cellSize);
    }

    @Override
    public void recycle(Buffer buffer) {
        if (!(buffer instanceof HeapByteBuffer pooled)) {
            throw new IllegalArgumentException("the buffer was not lent by this pool, or was returned already");
        }

        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            // claims the return once: a foreign buffer, or one that came back already, is refused
            if (!pooled.takeBack(this)) {
                throw new IllegalArgumentException("the buffer was not lent by this pool, or was returned already");
            }
            byte[] cell = pooled.pooledCell();
            if (zeroOnRecycle) {
                java.util.Arrays.fill(cell, (byte) 0);
            }
            borrowed--;
            free.push(cell);
        }
    }

    /**
     * Let's go of every free cell, leaving the heap to the GC.
     *
     * @throws IllegalStateException if cells are still out; return them and close again
     */
    @Override
    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            if (borrowed != 0) {
                throw new IllegalStateException(borrowed + " cells are still out; return them before closing the pool");
            }
            closed = true;
            free.clear();
        }
    }
}
