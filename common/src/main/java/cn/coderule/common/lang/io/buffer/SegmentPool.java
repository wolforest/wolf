package cn.coderule.common.lang.io.buffer;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;

/**
 * A pool of fixed size native cells that {@link SegmentBuffer} is handed out over.
 *
 * <p>The pool owns one long lived shared arena and carves {@code cells} cells of {@code cellSize}
 * bytes from it. {@link #acquire()} wraps a free cell into a buffer; closing that buffer returns
 * the cell to the pool and nothing is freed. {@link #close()} closes the arena, which frees every
 * cell at once, whether it is out or not.
 *
 * <p>The content of an acquired buffer is the residue of its previous use, never zeroed: whoever
 * acquires it has to write before it reads. The position and the limit are clean, position 0,
 * limit the cell size, and the byte order is big-endian, like any other buffer.
 *
 * <p>The pool fails fast: acquiring from an exhausted or closed pool throws, and a pool with
 * cells still out refuses to close, so that a lost cell is seen instead of quietly leaked.
 */
public final class SegmentPool implements AutoCloseable {

    private final Arena arena;
    private final int cellSize;
    /** the free cells, as a stack so that the most recently returned cell is handed out first */
    private final ArrayDeque<MemorySegment> free;
    private int leased;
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

    /** the size of every cell, in bytes */
    public int cellSize() {
        return cellSize;
    }

    /**
     * Wraps a free cell into a buffer, over the whole cell: position 0, limit the cell size,
     * writable, big-endian. The content is the residue of its previous use.
     *
     * @throws IllegalStateException if the pool is closed or no cell is free
     */
    public Buffer acquire() {
        MemorySegment cell;
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            cell = free.poll();
            if (cell == null) {
                throw new IllegalStateException("pool exhausted: all " + leased + " cells are out");
            }
            leased++;
        }
        return SegmentBuffer.pooled(cell, this);
    }

    /** takes the cell back; called by the buffer on close, at most once for every cell */
    void release(MemorySegment cell) {
        synchronized (this) {
            // once the pool is closed the arena is gone, there is nothing to return into
            if (!closed) {
                free.push(cell);
                leased--;
            }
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
            if (leased > 0) {
                throw new IllegalStateException(leased + " cells are still out; return them before closing the pool");
            }
            closed = true;
        }
        arena.close();
    }
}
