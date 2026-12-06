package cn.coderule.common.lang.io.buffer;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * A pool of fixed size native cells that {@link SegmentBuffer} is handed out over.
 *
 * <p>The pool owns one long lived shared arena and carves {@code cells} cells of {@code cellSize}
 * bytes from it. {@link #acquire()} wraps a free cell into a buffer; closing that buffer returns
 * the cell to the pool and nothing is freed. {@link #close()} closes the arena, which frees every
 * cell at once, whether it is out or not.
 *
 * <p>The pool fails fast: acquiring from an exhausted or closed pool throws, and a pool with
 * cells still out refuses to close, so that a lost cell is seen instead of quietly leaked.
 */
public final class SegmentPool implements BufferPool {

    private final Arena arena;
    private final int cellSize;
    /** the free cells, as a stack so that the most recently returned cell is handed out first */
    private final ArrayDeque<MemorySegment> free;
    /** the cells that are out, compared by identity so that a cell is never counted twice */
    private final Set<MemorySegment> outstanding = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean closed;

    /**
     * @param cells    how many cells the pool has; acquiring more than {@code cells} buffers
     *                 without returning them throws
     * @param cellSize the size of every cell, in bytes
     */
    public SegmentPool(int cells, int cellSize) {
        if (cells <= 0) {
            throw new IllegalArgumentException("cells must be positive: " + cells);
        }
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive: " + cellSize);
        }
        this.arena = Arena.ofShared();
        this.cellSize = cellSize;
        this.free = new ArrayDeque<>(cells);
        for (int i = 0; i < cells; i++) {
            free.push(arena.allocate(cellSize));
        }
    }

    @Override
    public int cellSize() {
        return cellSize;
    }

    @Override
    public Buffer acquire() {
        MemorySegment cell;
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            cell = free.poll();
            if (cell == null) {
                throw new IllegalStateException("pool exhausted: all " + outstanding.size() + " cells are out");
            }
            outstanding.add(cell);
        }
        return SegmentBuffer.pooled(cell, this);
    }

    @Override
    public void recycle(Buffer buffer) {
        if (!(buffer instanceof SegmentBuffer borrowed) || borrowed.pool != this) {
            throw new IllegalArgumentException("the buffer was not lent by this pool");
        }
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            // a cell that is not out, or that came back already, is refused instead of handed out twice
            if (!outstanding.remove(borrowed.cell())) {
                throw new IllegalArgumentException("the cell of the buffer was returned already");
            }
            free.push(borrowed.cell());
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
            if (!outstanding.isEmpty()) {
                throw new IllegalStateException(outstanding.size() + " cells are still out; return them before closing the pool");
            }
            closed = true;
        }
        arena.close();
    }
}
