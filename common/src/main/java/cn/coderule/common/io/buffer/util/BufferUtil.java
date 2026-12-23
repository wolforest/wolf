package cn.coderule.common.io.buffer.util;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.util.io.codec.SerializeUtil;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnknownHostException;
import java.net.UnixDomainSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

/**
 * Writes and reads the common wire values of a {@link Buffer} at an absolute index, leaving the
 * cursor of the buffer untouched:
 *  - a socket address: the raw IP address (4 bytes for IPv4, 16 bytes for IPv6) followed by the
 *    port as a 4-byte big-endian int, the same layout as NetworkUtil.socketAddress2Bytes; a file
 *    socket address is the path as a length-prefixed UTF-8 string (INT prefix)
 *  - a string: a length prefix in the given unit followed by the UTF-8 bytes
 *  - a map: a length prefix in the given unit followed by the Fory-serialized map bytes,
 *    supporting {@code Map<String, String>}, {@code Map<String, Integer>} and
 *    {@code Map<String, Long>}
 *
 * <p>Every read returns only the decoded value and leaves the cursor of the buffer untouched.
 */
public class BufferUtil {

    public static void writeSocketAddress(Buffer buffer, int index, SocketAddress address) {
        writeSocketAddress(buffer, index, address, SocketAddressType.AUTO);
    }

    public static void writeSocketAddress(Buffer buffer, int index, SocketAddress address, SocketAddressType type) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(type, "type");

        SocketAddressType actualType = resolveSocketAddressType(address, type);
        switch (actualType) {
            case IPV4 -> writeInetSocketAddress(buffer, index, address, 4);
            case IPV6 -> writeInetSocketAddress(buffer, index, address, 16);
            case FILE -> writeFileSocketAddress(buffer, index, address);
            default -> throw new IllegalArgumentException("unsupported socket address type: " + actualType);
        }
    }

    public static void writeString(Buffer buffer, int index, String str) {
        writeString(buffer, index, str, LengthUnit.INT);
    }

    public static void writeString(Buffer buffer, int index, String str, LengthUnit unit) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(str, "str");
        Objects.requireNonNull(unit, "unit");

        byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
        writePrefixedBytes(buffer, index, bytes, unit);
    }

    public static void writeBytes(Buffer buffer, int index, String str) {
        writeString(buffer, index, str, LengthUnit.INT);
    }

    public static void writeBytes(Buffer buffer, int index, String str, LengthUnit unit) {
        writeString(buffer, index, str, unit);
    }

    public static void writeStringMap(Buffer buffer, int index, Map<String, String> map) {
        writeStringMap(buffer, index, map, LengthUnit.INT);
    }

    public static void writeStringMap(Buffer buffer, int index, Map<String, String> map, LengthUnit unit) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(unit, "unit");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeStringMap(map), unit);
    }

    public static void writeIntegerMap(Buffer buffer, int index, Map<String, Integer> map) {
        writeIntegerMap(buffer, index, map, LengthUnit.INT);
    }

    public static void writeIntegerMap(Buffer buffer, int index, Map<String, Integer> map, LengthUnit unit) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(unit, "unit");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeIntegerMap(map), unit);
    }

    public static void writeLongMap(Buffer buffer, int index, Map<String, Long> map) {
        writeLongMap(buffer, index, map, LengthUnit.INT);
    }

    public static void writeLongMap(Buffer buffer, int index, Map<String, Long> map, LengthUnit unit) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(unit, "unit");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeLongMap(map), unit);
    }

    /**
     * Reads the socket address written by {@link #writeSocketAddress(Buffer, int, SocketAddress,
     * SocketAddressType)}.
     *
     * @param type the type the wire carries no tag for: IPV4, IPV6 or FILE
     * @return the socket address
     * @throws IllegalArgumentException if the type is AUTO, or the port is out of range
     */
    public static SocketAddress readSocketAddress(Buffer buffer, int index, SocketAddressType type) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(type, "type");

        return switch (type) {
            case IPV4 -> readInetSocketAddress(buffer, index, 4);
            case IPV6 -> readInetSocketAddress(buffer, index, 16);
            case FILE -> UnixDomainSocketAddress.of(readString(buffer, index, LengthUnit.INT));
            case AUTO -> throw new IllegalArgumentException(
                "the wire format has no address type: pass IPV4, IPV6 or FILE");
        };
    }

    public static String readString(Buffer buffer, int index) {
        return readString(buffer, index, LengthUnit.INT);
    }

    public static String readString(Buffer buffer, int index, LengthUnit unit) {
        return new String(readBytes(buffer, index, unit), StandardCharsets.UTF_8);
    }

    public static byte[] readBytes(Buffer buffer, int index) {
        return readBytes(buffer, index, LengthUnit.INT);
    }

    public static byte[] readBytes(Buffer buffer, int index, LengthUnit unit) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(unit, "unit");

        int length = readLength(buffer, index, unit);
        byte[] bytes = new byte[length];
        buffer.get(index + unit.size(), bytes);
        return bytes;
    }

    public static Map<String, String> readStringMap(Buffer buffer, int index) {
        return readStringMap(buffer, index, LengthUnit.INT);
    }

    public static Map<String, String> readStringMap(Buffer buffer, int index, LengthUnit unit) {
        return SerializeUtil.deserializeStringMap(readBytes(buffer, index, unit));
    }

    public static Map<String, Integer> readIntegerMap(Buffer buffer, int index) {
        return readIntegerMap(buffer, index, LengthUnit.INT);
    }

    public static Map<String, Integer> readIntegerMap(Buffer buffer, int index, LengthUnit unit) {
        return SerializeUtil.deserializeIntegerMap(readBytes(buffer, index, unit));
    }

    public static Map<String, Long> readLongMap(Buffer buffer, int index) {
        return readLongMap(buffer, index, LengthUnit.INT);
    }

    public static Map<String, Long> readLongMap(Buffer buffer, int index, LengthUnit unit) {
        return SerializeUtil.deserializeLongMap(readBytes(buffer, index, unit));
    }

    private static SocketAddressType resolveSocketAddressType(SocketAddress address, SocketAddressType type) {
        if (type != SocketAddressType.AUTO) {
            return type;
        }
        if (address instanceof InetSocketAddress inetSocketAddress) {
            InetAddress inetAddress = inetSocketAddress.getAddress();
            if (inetAddress == null) {
                throw new IllegalArgumentException("unresolved socket address: " + address);
            }
            return inetAddress instanceof Inet4Address ? SocketAddressType.IPV4 : SocketAddressType.IPV6;
        }
        if (address instanceof UnixDomainSocketAddress) {
            return SocketAddressType.FILE;
        }
        throw new IllegalArgumentException("unsupported socket address: " + address);
    }

    private static void writeInetSocketAddress(Buffer buffer, int index, SocketAddress address, int length) {
        if (!(address instanceof InetSocketAddress inetSocketAddress)) {
            throw new IllegalArgumentException("not an inet socket address: " + address);
        }
        InetAddress inetAddress = inetSocketAddress.getAddress();
        if (inetAddress == null) {
            throw new IllegalArgumentException("unresolved socket address: " + address);
        }
        byte[] ip = inetAddress.getAddress();
        if (ip.length != length) {
            throw new IllegalArgumentException(
                "not an IPv" + (length == 4 ? "4" : "6") + " socket address: " + address);
        }
        buffer.put(index, ip);
        buffer.putInt(index + ip.length, inetSocketAddress.getPort());
    }

    private static void writeFileSocketAddress(Buffer buffer, int index, SocketAddress address) {
        if (!(address instanceof UnixDomainSocketAddress unixDomainSocketAddress)) {
            throw new IllegalArgumentException("not a file socket address: " + address);
        }
        writeString(buffer, index, unixDomainSocketAddress.getPath().toString());
    }

    private static SocketAddress readInetSocketAddress(Buffer buffer, int index, int length) {
        byte[] ip = new byte[length];
        buffer.get(index, ip);
        int port = buffer.getInt(index + length);
        try {
            return new InetSocketAddress(InetAddress.getByAddress(ip), port);
        } catch (UnknownHostException e) {
            // unreachable: ip is 4 or 16 bytes long
            throw new IllegalArgumentException("illegal ip bytes", e);
        }
    }

    private static void writePrefixedBytes(Buffer buffer, int index, byte[] bytes, LengthUnit unit) {
        int prefixLength = writeLength(buffer, index, bytes.length, unit);
        buffer.put(index + prefixLength, bytes);
    }

    /** writes the length prefix in the unit, returns how many bytes it takes */
    private static int writeLength(Buffer buffer, int index, int length, LengthUnit unit) {
        switch (unit) {
            case BYTE -> {
                requireFits(length, 0xFF, unit);
                buffer.put(index, (byte) length);
            }
            case SHORT -> {
                requireFits(length, 0xFFFF, unit);
                buffer.putShort(index, (short) length);
            }
            case INT -> buffer.putInt(index, length);
            case LONG -> buffer.putLong(index, length);
        }
        return unit.size();
    }

    private static int readLength(Buffer buffer, int index, LengthUnit unit) {
        int length = switch (unit) {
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

    private static void requireFits(int length, int max, LengthUnit unit) {
        if (length > max) {
            throw new IllegalArgumentException("length does not fit in a " + unit + ": " + length);
        }
    }

}
