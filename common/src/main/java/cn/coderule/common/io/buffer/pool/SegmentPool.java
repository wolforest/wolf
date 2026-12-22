package cn.coderule.common.io.buffer.pool;

import cn.coderule.common.io.buffer.BufferPool;
import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.impl.SegmentBuffer;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;

/**
 * A pool of fixed size native cells that {@link SegmentBuffer} is handed out over.
 *
 * <p>The pool owns one long-lived shared arena and carves {@code cells} cells of {@code cellSize}
 * bytes from it. {@link #acquire()} wraps a free cell into a buffer; closing that buffer returns
 * the cell to the pool and nothing is freed. {@link #close()} refuses while cells are still out;
 * once all of them are back it closes the arena, which frees every cell at once.
 *
 * <p>By default, the pool grows when its cells run out: acquire then hands out a buffer over
 * storage of its own, whose close frees that storage instead of returning a cell to the pool.
 * Built with {@code grow} false, it fails fast instead: acquire throws when no cell is free.
 * Acquiring from a closed pool throws either way, and a pool with cells still out refuses to
 * close, so that a lost cell is seen instead of quietly leaked.
 */
public final class SegmentPool implements BufferPool {

    private final Arena arena;
    private final int cellSize;
    /** the free cells, as a stack so that the most recently returned cell is handed out first */
    private final ArrayDeque<MemorySegment> free;
    /** how many cells are out; the leak ledger that {@link #close()} checks */
    private int borrowed;
    /** whether acquire grows over storage of its own when no cell is free, instead of failing */
    private final boolean grow;
    /** whether recycle writes 0 over the cell, so that the residue never reaches the next borrower */
    private final boolean zeroOnRecycle;
    private boolean closed;

    /** the same as {@code SegmentPool(cells, cellSize, true, false)} */
    public SegmentPool(int cells, int cellSize) {
        this(cells, cellSize, true, false);
    }

    /** the same as {@code SegmentPool(cells, cellSize, grow, false)} */
    public SegmentPool(int cells, int cellSize, boolean grow) {
        this(cells, cellSize, grow, false);
    }

    /**
     * @param cells         how many cells the pool has
     * @param cellSize      the size of every cell, in bytes
     * @param grow          what acquire does when no cell is free: true hands out a buffer over
     *                      storage of its own, whose close frees that storage; false throws
     * @param zeroOnRecycle true writes 0 over a cell when it comes back, so that the residue of
     *                      the work with it never reaches the next borrower
     */
    public SegmentPool(int cells, int cellSize, boolean grow, boolean zeroOnRecycle) {
        if (cells <= 0) {
            throw new IllegalArgumentException("cells must be positive: " + cells);
        }
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive: " + cellSize);
        }
        this.arena = Arena.ofShared();
        this.cellSize = cellSize;
        this.grow = grow;
        this.zeroOnRecycle = zeroOnRecycle;
        this.free = new ArrayDeque<>(cells);
        for (int i = 0; i < cells; i++) {
            free.push(arena.allocate(cellSize));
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
     * own, confined to the acquiring thread (see {@link SegmentBuffer#allocate}), and closing it
     * frees that storage instead of returning a cell. A pool that does not grow throws instead.
     *
     * @throws IllegalStateException if the pool is closed or, without growing, no cell is free
     */
    @Override
    public Buffer acquire() {
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            MemorySegment cell = free.poll();
            if (cell != null) {
                borrowed++;
                return SegmentBuffer.pooled(cell, this);
            }
            if (!grow) {
                throw new IllegalStateException("pool exhausted: all " + borrowed + " cells are out");
            }
        }
        // no cell free: the pool grows, over storage that only the buffer itself owns
        return SegmentBuffer.allocate(cellSize);
    }

    @Override
    public void recycle(Buffer buffer) {
        if (!(buffer instanceof SegmentBuffer pooled)) {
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
            MemorySegment cell = pooled.pooledCell();
            if (zeroOnRecycle) {
                cell.fill((byte) 0);
            }
            borrowed--;
            free.push(cell);
        }
    }

    /**
     * Closes the arena and frees every cell at once.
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
        }
        arena.close();
    }
}
