package cn.coderule.common.lang.io.buffer;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;

/** native storage that an arena of this storage keeps alive */
final class SegmentStorage extends Storage {

    private final MemorySegment segment;
    private final Arena arena;

    private SegmentStorage(MemorySegment segment, Arena arena) {
        super(segment.asByteBuffer());
        this.segment = segment;
        this.arena = arena;
    }

    static SegmentStorage ofSize(int size) {
        // shared: the buffer may be handed to, and closed from, another thread
        Arena arena = Arena.ofShared();
        return new SegmentStorage(arena.allocate(size), arena);
    }

    @Override
    MemorySegment segment() {
        return segment;
    }

    @Override
    boolean isDirect() {
        return true;
    }

    @Override
    void free() {
        arena.close();
    }
}
