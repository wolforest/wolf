package cn.coderule.common.lang.io.buffer;

/**
 * A pool of fixed size cells that buffers are lent out over.
 *
 * <p>{@link #acquire()} wraps a free cell into a buffer; closing that buffer returns the cell to
 * the pool. The content of an acquired buffer is the residue of its previous use, never zeroed —
 * whoever acquires it has to write before it reads. The cursor is clean, position 0, limit the
 * cell size, and the byte order is big-endian, like any other buffer.
 *
 * <p>{@link #recycle(Buffer)} is the return path the borrowed buffer takes on close; it is not
 * for application code. Implementations defend it: a buffer that was not lent by the pool, or
 * that was returned already, is refused.
 */
public interface BufferPool extends AutoCloseable {

    /** the size of every cell, in bytes */
    int cellSize();

    /**
     * Wraps a free cell into a buffer over the whole cell: position 0, limit the cell size,
     * writable, big-endian.
     *
     * @throws IllegalStateException if the pool is closed or no cell is free
     */
    Buffer acquire();

    /**
     * Takes the cell of the buffer back. Called by the borrowed buffer when it is closed, at
     * most once for every cell; not for application code.
     *
     * @throws IllegalArgumentException if the buffer was not lent by this pool, or was returned
     *                                  already
     */
    void recycle(Buffer buffer);

    /**
     * Frees every cell at once.
     *
     * @throws IllegalStateException if cells are still out; return them and close again
     */
    @Override
    void close();
}
