package cn.coderule.common.lang.io.buffer;

/**
 * Where a {@link Buffer} keeps its content.
 */
public enum BufferType {
    /** a heap byte[] */
    ARRAY,
    /** a direct ByteBuffer */
    BUFFER,
    /** a native MemorySegment kept alive by an arena */
    SEGMENT;

    /** the foreign memory API is final from this JDK on, before it is a preview */
    private static final int FINAL_FOREIGN_API = 22;

    /**
     * @return false only for {@link #SEGMENT} on a JDK where the foreign memory API is still a
     *         preview, so that {@link Buffer#of(BufferType, int)} is not offered there
     */
    public boolean isSupported() {
        return this != SEGMENT || Runtime.version().feature() >= FINAL_FOREIGN_API;
    }
}
