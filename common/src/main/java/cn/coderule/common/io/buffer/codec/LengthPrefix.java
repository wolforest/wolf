package cn.coderule.common.io.buffer.codec;

import cn.coderule.common.io.buffer.Buffer;

/**
 * The width of a length prefix: the bytes that precede a variable length payload.
 */
public enum LengthPrefix {
    BYTE(1),
    SHORT(2),
    INT(4),
    LONG(8);

    private final int size;

    LengthPrefix(int size) {
        this.size = size;
    }

    /** how many bytes the length prefix takes */
    public int size() {
        return size;
    }

    /** writes length as this prefix at index, returns how many bytes it takes */
    int write(Buffer buffer, int index, int length) {
        switch (this) {
            case BYTE -> {
                requireFits(length, 0xFF);
                buffer.put(index, (byte) length);
            }
            case SHORT -> {
                requireFits(length, 0xFFFF);
                buffer.putShort(index, (short) length);
            }
            case INT -> buffer.putInt(index, length);
            case LONG -> buffer.putLong(index, length);
        }
        return size;
    }

    /** reads the length from this prefix at index */
    int read(Buffer buffer, int index) {
        int length = switch (this) {
            case BYTE -> buffer.get(index) & 0xFF;
            case SHORT -> Short.toUnsignedInt(buffer.getShort(index));
            case INT -> buffer.getInt(index);
            case LONG -> {
                long value = buffer.getLong(index);
                if (value < 0 || value > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("length out of range: " + value);
                }
                yield (int) value;
            }
        };
        if (length < 0) {
            throw new IllegalArgumentException("negative length: " + length);
        }
        return length;
    }

    private void requireFits(int length, int max) {
        if (length > max) {
            throw new IllegalArgumentException("length does not fit in a " + this + ": " + length);
        }
    }
}
