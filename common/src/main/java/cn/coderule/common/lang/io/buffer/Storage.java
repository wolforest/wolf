package cn.coderule.common.lang.io.buffer;

import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;

/**
 * Storage that one or more buffers look into. The buffer that created it releases it, once;
 * the views created by it find out through {@link #isReleased()}.
 */
sealed abstract class Storage permits ArrayStorage, BufferStorage, SegmentStorage {

    private volatile boolean released;

    /** the whole storage, used only through absolute methods, which never move position or limit */
    final ByteBuffer view;

    Storage(ByteBuffer view) {
        this.view = view;
    }

    /** the whole storage as a segment */
    abstract MemorySegment segment();

    /** true when the storage lives outside the heap */
    abstract boolean isDirect();

    /** frees the storage, heap storage has nothing to free */
    abstract void free();

    boolean isReleased() {
        return released;
    }

    /** at most once, whoever calls it and from whichever thread */
    void release() {
        if (released) {
            return;
        }

        synchronized (this) {
            if (released) {
                return;
            }

            released = true;
            free();
        }
    }
}
