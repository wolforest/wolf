package cn.coderule.common.lang.io.buffer;

/**
 * Where a {@link Buffer} keeps its content.
 */
public enum BufferType {
    /** a heap byte[], created as a {@link HeapByteBuffer} */
    ARRAY,
    /** a direct ByteBuffer, created as a {@link DirectByteBuffer} */
    BUFFER,
    /** a native MemorySegment kept alive by an arena, created as a {@link SegmentBuffer} */
    SEGMENT,
    /** the storage of a Netty ByteBuf, created as a {@link ByteBufBuffer} */
    BYTEBUF;

    /** the foreign memory API is final from this JDK on, before it is a preview */
    private static final int FINAL_FOREIGN_API = 22;

    /**
     * @return false only for {@link #SEGMENT} on a JDK where the foreign memory API is still a
     *         preview, so that {@link Buffers#allocate(BufferType, int)} does not offer it there
     */
    public boolean isSupported() {
        return this != SEGMENT || Runtime.version().feature() >= FINAL_FOREIGN_API;
    }
}
