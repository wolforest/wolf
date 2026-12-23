package cn.coderule.common.util.io.binary;

import io.netty.util.internal.PlatformDependent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.Objects;
import org.apache.commons.codec.DecoderException;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.io.EndianUtils;
import org.apache.commons.io.HexDump;

public class ByteUtil {

    public static String encodeHexString(byte[] data) {
        return Hex.encodeHexString(data);
    }

    public static String encodeHexString(byte[] data, boolean toLowerCase) {
        return Hex.encodeHexString(data, toLowerCase);
    }

    /** the counterpart of {@link #encodeHexString(byte[])}, upper and lower case digits are both accepted */
    public static byte[] decodeHex(String hex) {
        if (hex == null) {
            return null;
        }
        try {
            return Hex.decodeHex(hex);
        } catch (DecoderException e) {
            throw new IllegalArgumentException("illegal hex string", e);
        }
    }

    public static void cleanBuffer(ByteBuffer buffer) {
        // JDK 25 disabled sun.misc.Unsafe memory-access methods,
        // Netty's CleanerJava25 then rejects buffers not allocated by Netty itself.
        // fallback: drop the reference and let the GC cleaner unmap it.
        // PlatformDependent.freeDirectBuffer(buffer);
    }

    public static long directBufferAddress(ByteBuffer buffer) {
        return PlatformDependent.directBufferAddress(buffer);
    }

    // ---------- JDK ByteBuffer: big endian numbers ----------
    public static byte[] toByte(Long v) {
        ByteBuffer tmp = ByteBuffer.allocate(8);
        tmp.putLong(v);
        return tmp.array();
    }

    public static byte[] toByte(Integer v) {
        ByteBuffer tmp = ByteBuffer.allocate(4);
        tmp.putInt(v);
        return tmp.array();
    }

    public static byte[] toByte(Short v) {
        ByteBuffer tmp = ByteBuffer.allocate(2);
        tmp.putShort(v);
        return tmp.array();
    }

    /** reads the first 8 bytes, the layout written by {@link #toByte(Long)} */
    public static long toLong(byte[] bytes) {
        return ByteBuffer.wrap(bytes).getLong();
    }

    /** reads the first 4 bytes, the layout written by {@link #toByte(Integer)} */
    public static int toInt(byte[] bytes) {
        return ByteBuffer.wrap(bytes).getInt();
    }

    /** reads the first 2 bytes, the layout written by {@link #toByte(Short)} */
    public static short toShort(byte[] bytes) {
        return ByteBuffer.wrap(bytes).getShort();
    }

    public static int setBit(int value, int index, boolean flag) {
        if (flag) {
            return (int) (value | (1L << index));
        } else {
            return (int) (value & ~(1L << index));
        }
    }

    public static boolean getBit(int value, int index) {
        return (value & (1L << index)) != 0;
    }

    // ---------- commons-io thin wrappers: EndianUtils (little endian, the least significant byte first) ----------
    public static short readSwappedShort(byte[] data, int offset) {
        return EndianUtils.readSwappedShort(data, offset);
    }

    public static int readSwappedInteger(byte[] data, int offset) {
        return EndianUtils.readSwappedInteger(data, offset);
    }

    public static long readSwappedLong(byte[] data, int offset) {
        return EndianUtils.readSwappedLong(data, offset);
    }

    public static void writeSwappedShort(byte[] data, int offset, short value) {
        EndianUtils.writeSwappedShort(data, offset, value);
    }

    public static void writeSwappedInteger(byte[] data, int offset, int value) {
        EndianUtils.writeSwappedInteger(data, offset, value);
    }

    public static void writeSwappedLong(byte[] data, int offset, long value) {
        EndianUtils.writeSwappedLong(data, offset, value);
    }

    // ---------- commons-io thin wrappers: HexDump ----------
    /** an offset / hex bytes / ascii rendering, one line per 16 bytes, as produced by {@link HexDump} */
    public static String hexDump(byte[] data) {
        Objects.requireNonNull(data, "data");

        // HexDump reads the first byte unconditionally and fails on an empty array
        if (data.length == 0) {
            return "";
        }

        StringBuilder dump = new StringBuilder();
        try {
            HexDump.dump(data, dump);
        } catch (IOException e) {
            // only an Appendable such as a Writer can throw, a StringBuilder cannot
            throw new UncheckedIOException(e);
        }
        return dump.toString();
    }
}
