/**
 * A byte buffer over heap or off-heap storage, with pools for fixed size cells.
 *
 * <pre>
 * contract    Buffer (interface)         BufferPool (interface)
 * facade      Buffers (static factories: allocate, allocateDirect, wrap, pool)
 * vocabulary  BufferType (enum: ARRAY, BUFFER, SEGMENT, BYTEBUF)
 *
 * codec/
 *   BufferWriter       (writes wire values at an absolute index)
 *   BufferReader       (reads wire values at an absolute index)
 *   LengthPrefix       (width of a length prefix: BYTE, SHORT, INT, LONG)
 *   SocketAddressType  (address layout of the wire value)
 *
 * impl/
 *   HeapByteBuffer     ◀── pool/HeapPool      (byte[] cells, the heap is left to the GC)
 *   DirectByteBuffer   ◀── pool/DirectPool    (direct ByteBuffer cells, released on close)
 *   SegmentBuffer      ◀── pool/SegmentPool   (native cells, an arena of the pool)
 *   ByteBufBuffer      ◀── pool/ByteBufPool   (Netty ByteBuf cells, borrowed from Netty)
 * </pre>
 *
 * <p>Work with {@link Buffer} and {@link BufferPool}; create through {@link Buffers}. The
 * implementations and the pools are package private on purpose: every one of them is self-contained,
 * reaches its storage in the way that suits it, and is created only through the facades.
 */
package cn.coderule.common.io.buffer;
