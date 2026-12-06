package cn.coderule.common.lang.io.buffer;

import cn.coderule.common.util.lang.ByteUtil;
import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;

/** storage held by a ByteBuffer: what remains of it at the time of the call is the storage */
final class BufferStorage extends Storage {

    /** the buffer that was handed in: only it can be released */
    private final ByteBuffer buffer;

    BufferStorage(ByteBuffer buffer) {
        super(buffer.slice());
        this.buffer = buffer;
    }

    @Override
    MemorySegment segment() {
        return MemorySegment.ofBuffer(view);
    }

    @Override
    boolean isDirect() {
        return buffer.isDirect();
    }

    /**
     * Releases the buffer when the runtime allows it. The JDK has no public API for it, and from
     * JDK 25 on the helper refuses: there the Cleaner of the JVM frees the buffer instead, once it
     * is unreachable. Either way the buffer stays closed for every buffer that looks into it.
     */
    @Override
    void free() {
        try {
            ByteUtil.cleanBuffer(buffer);
        } catch (UnsupportedOperationException e) {
            // nothing to do: the buffer stays reachable through this storage until both are collected
        }
    }
}
