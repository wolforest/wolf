package cn.coderule.common.lang.io.buffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;

/**
 * A pool that borrows its memory from the pool of Netty: a thin wrapper over
 * {@link PooledByteBufAllocator}.
 *
 * <p>{@link #acquire()} allocates a direct buffer of the cell size through the allocator of
 * Netty, and closing the buffer hands the memory back to that pool. There is no bookkeeping of
 * our own: no cell count, no exhaustion, and nothing to free on {@link #close()}, because the
 * pool of Netty is global and outlives this pool. The capacity is rounded up to a size class, so
 * {@link Buffer#capacity()} may be more than the cell size, and the content of an acquired buffer
 * is the residue of its previous use, never zeroed — write before you read.
 *
 * <p>Where {@link SegmentPool} trades elasticity for a life of its own, this pool trades the leak
 * ledger for the recycling quality of Netty. Tuning the pool, its leak detection included, is the
 * business of Netty, see the {@code io.netty.allocator} and {@code io.netty.leakDetection} system
 * properties.
 */
public final class ByteBufPool implements BufferPool {

    private final PooledByteBufAllocator allocator;
    private final int cellSize;

    /**
     * @param cellSize the size every acquired buffer asks the allocator for; the capacity of the
     *                 buffer may be rounded up to a size class
     */
    public ByteBufPool(int cellSize) {
        this(PooledByteBufAllocator.DEFAULT, cellSize);
    }

    /** the same, through an allocator of the caller's choosing */
    public ByteBufPool(PooledByteBufAllocator allocator, int cellSize) {
        if (allocator == null) {
            throw new IllegalArgumentException("allocator must be set");
        }
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive: " + cellSize);
        }
        this.allocator = allocator;
        this.cellSize = cellSize;
    }

    @Override
    public int cellSize() {
        return cellSize;
    }

    @Override
    public Buffer acquire() {
        return ByteBufBuffer.pooled(allocator.directBuffer(cellSize), this);
    }

    @Override
    public void recycle(Buffer buffer) {
        if (!(buffer instanceof ByteBufBuffer borrowed) || borrowed.pool != this) {
            throw new IllegalArgumentException("the buffer was not lent by this pool");
        }
        // the reference count is the state of the return: zero means the buffer came back already
        if (borrowed.byteBuf().refCnt() == 0) {
            throw new IllegalArgumentException("the buffer was returned already");
        }
        borrowed.byteBuf().release();
    }

    /**
     * Nothing to free: the memory lives in the global pool of Netty, which outlives this pool.
     * Buffers that are out keep working, and the pool keeps handing memory out.
     */
    @Override
    public void close() {
    }
}
