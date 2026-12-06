package cn.coderule.common.lang.io.buffer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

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
 *
 * <p>Unbounded by default, the pool can also be built with a cap: once that many buffers are out,
 * acquire grows over buffers the pool does not track, or fails fast, whichever was chosen.
 */
public final class ByteBufPool implements BufferPool {

    private final PooledByteBufAllocator allocator;
    private final int cellSize;
    /** whether acquire grows over buffers the pool does not track once the cap is reached */
    private final boolean grow;
    /** at most this many tracked buffers are out at once; 0 means unbounded */
    private final int maxBorrowed;
    /** whether recycle writes 0 over the buffer, so that the residue never reaches the next borrower */
    private final boolean zeroOnRecycle;
    /** the tracked buffers that are out, compared by identity; only kept when the pool is capped */
    private final Set<ByteBuf> outstanding = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean closed;

    /** unbounded: acquire always succeeds, the pool of Netty grows with the load */
    public ByteBufPool(int cellSize) {
        this(PooledByteBufAllocator.DEFAULT, cellSize, 0, true, false);
    }

    /**
     * @param cellSize    the size every acquired buffer asks the allocator for; the capacity of
     *                    the buffer may be rounded up to a size class
     * @param maxBorrowed at most this many tracked buffers are out at once; 0 means unbounded
     * @param grow        what acquire does once the cap is reached: true hands out a buffer the
     *                    pool does not track, whose close releases it; false throws
     */
    public ByteBufPool(int cellSize, int maxBorrowed, boolean grow) {
        this(PooledByteBufAllocator.DEFAULT, cellSize, maxBorrowed, grow, false);
    }

    /**
     * @param cellSize      the size every acquired buffer asks the allocator for; the capacity of
     *                      the buffer may be rounded up to a size class
     * @param maxBorrowed   at most this many tracked buffers are out at once; 0 means unbounded
     * @param grow          what acquire does once the cap is reached: true hands out a buffer the
     *                      pool does not track, whose close releases it; false throws
     * @param zeroOnRecycle true writes 0 over the buffer when it comes back, before the memory
     *                      goes back to the pool of Netty, so that the residue of the work with
     *                      it never reaches the next borrower
     */
    public ByteBufPool(int cellSize, int maxBorrowed, boolean grow, boolean zeroOnRecycle) {
        this(PooledByteBufAllocator.DEFAULT, cellSize, maxBorrowed, grow, zeroOnRecycle);
    }

    /** the same, through an allocator of the caller's choosing */
    public ByteBufPool(PooledByteBufAllocator allocator, int cellSize) {
        this(allocator, cellSize, 0, true, false);
    }

    /** the same, through an allocator of the caller's choosing */
    public ByteBufPool(PooledByteBufAllocator allocator, int cellSize, int maxBorrowed, boolean grow) {
        this(allocator, cellSize, maxBorrowed, grow, false);
    }

    /**
     * @param maxBorrowed   at most this many tracked buffers are out at once; 0 means unbounded
     * @param grow          what acquire does once the cap is reached: true hands out a buffer the
     *                      pool does not track, whose close releases it; false throws
     * @param zeroOnRecycle true writes 0 over the buffer when it comes back, before the memory
     *                      goes back to the pool of Netty, so that the residue of the work with
     *                      it never reaches the next borrower
     */
    public ByteBufPool(PooledByteBufAllocator allocator, int cellSize, int maxBorrowed, boolean grow, boolean zeroOnRecycle) {
        if (allocator == null) {
            throw new IllegalArgumentException("allocator must be set");
        }
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive: " + cellSize);
        }
        if (maxBorrowed < 0) {
            throw new IllegalArgumentException("maxBorrowed must not be negative: " + maxBorrowed);
        }
        if (!grow && maxBorrowed == 0) {
            throw new IllegalArgumentException("a pool that does not grow needs a positive maxBorrowed");
        }
        this.allocator = allocator;
        this.cellSize = cellSize;
        this.maxBorrowed = maxBorrowed;
        this.grow = grow;
        this.zeroOnRecycle = zeroOnRecycle;
    }

    @Override
    public int cellSize() {
        return cellSize;
    }

    /**
     * Allocates a direct buffer of the cell size through the allocator, and lends it out. Once
     * the cap is reached, the pool grows over buffers it does not track, or fails fast, whichever
     * was chosen.
     *
     * @throws IllegalStateException if the pool is capped and does not grow, and the cap is
     *                               reached
     */
    @Override
    public Buffer acquire() {
        synchronized (this) {
            if (closed) {
                throw new IllegalStateException("pool is closed");
            }
            if (maxBorrowed > 0 && outstanding.size() >= maxBorrowed) {
                if (!grow) {
                    throw new IllegalStateException("pool exhausted: all " + maxBorrowed + " buffers are out");
                }
                // over the cap: the buffer is not tracked, its close releases the memory itself
                return new ByteBufBuffer(Unpooled.directBuffer(cellSize), 0, cellSize, false, true);
            }
        }
        ByteBuf cell = allocator.directBuffer(cellSize);
        if (maxBorrowed > 0) {
            synchronized (this) {
                if (closed) {
                    cell.release();
                    throw new IllegalStateException("pool is closed");
                }
                outstanding.add(cell);
            }
        }
        return ByteBufBuffer.pooled(cell, this);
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
        ByteBuf cell = borrowed.byteBuf();
        synchronized (this) {
            // a pool that has closed has nothing to track any more, the memory still goes back
            if (maxBorrowed > 0) {
                outstanding.remove(cell);
            }
        }
        if (zeroOnRecycle) {
            cell.setZero(0, cell.capacity());
        }
        cell.release();
    }

    /**
     * Nothing to free: the memory lives in the global pool of Netty, which outlives this pool.
     * Buffers that are out keep working, and the pool keeps handing memory out.
     */
    @Override
    public void close() {
    }
}
