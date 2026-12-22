package cn.coderule.common.io.buffer.util;

public enum LengthUnit {
    BYTE(1),
    SHORT(2),
    INT(4),
    LONG(8);

    private final int size;

    LengthUnit(int size) {
        this.size = size;
    }

    /** how many bytes the length prefix of the unit takes */
    public int size() {
        return size;
    }
}
