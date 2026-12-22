package cn.coderule.common.io.buffer;

/**
 * A pool of fixed size cells that buffers are lent out over.
 *
 * <p>{@link #acquire()} wraps a free cell into a buffer; closing that buffer returns the cell to
 * the pool. The content of an acquired buffer is the residue of its previous use, never zeroed —
 * whoever acquires it has to write before it reads — unless the pool was built with
 * {@code zeroOnRecycle}, which clears the cell on its way back; a buffer handed out by the grow
 * path is fresh storage of its own, zeroed. The cursor is clean, position 0, limit the cell
 * size, and the byte order is big-endian, like any other buffer.
 *
 * <p>{@link #recycle(Buffer)} is the return path the borrowed buffer takes on close; it is not
 * for application code. Implementations defend it: a buffer that was not lent by the pool, or
 * that was returned already, is refused.
 *
 * <p>The pools are thread safe: acquire, recycle and close may be called from any thread. One
 * pool serializes its operations on a single monitor, so a hot path shared by many threads
 * shards its load over several pools instead of contending on one.
 *
 * <p>Everything else is strategy: a pool may own a fixed set of cells, see {@link SegmentPool},
 * or borrow its memory from a global allocator, see {@link ByteBufPool}; one grows over its
 * cells when they run out and grows without limit beyond them, the other never runs out. What
 * the interface fixes is the lending, the returning and the shape of the buffer, not the policy.
 */
public interface BufferPool extends AutoCloseable {

    /** the size of every cell, in bytes */
    int cellSize();

    /**
     * Wraps a free cell into a buffer over the whole cell: position 0, limit the cell size,
     * writable, big-endian. What happens when no cell is free is strategy: the pool may grow,
     * handing out a buffer over storage of its own, or fail fast.
     *
     * @throws IllegalStateException if the pool is closed
     */
    Buffer acquire();

    /**
     * Takes the cell of the buffer back. Called by the borrowed buffer when it is closed, at
     * most once for every cell; not for application code.
     *
     * @throws IllegalArgumentException if the buffer was not lent by this pool, or was returned
     *                                  already
     * @throws IllegalStateException    if the pool is closed
     */
    void recycle(Buffer buffer);

    /**
     * Frees what the pool owns, if anything. A pool that owns its cells frees them here and
     * refuses while cells are still out; a pool that borrows its memory from a global allocator,
     * such as the pool of Netty, has nothing of its own to free.
     */
    @Override
    void close();
}
