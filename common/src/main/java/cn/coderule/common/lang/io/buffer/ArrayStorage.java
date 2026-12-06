package cn.coderule.common.lang.io.buffer;

import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;

/** heap storage: the array is left to the GC */
final class ArrayStorage extends Storage {

    private final byte[] array;

    ArrayStorage(byte[] array) {
        super(ByteBuffer.wrap(array));
        this.array = array;
    }

    byte[] array() {
        return array;
    }

    @Override
    MemorySegment segment() {
        return MemorySegment.ofArray(array);
    }

    @Override
    boolean isDirect() {
        return false;
    }

    @Override
    void free() {
        // nothing to free
    }
}
