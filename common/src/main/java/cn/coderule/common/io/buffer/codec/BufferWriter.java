package cn.coderule.common.io.buffer.codec;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.util.io.codec.SerializeUtil;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnixDomainSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

/**
 * Writes the common wire values of a {@link Buffer} at an absolute index, leaving the cursor of
 * the buffer untouched:
 *  - a socket address: the raw IP address (4 bytes for IPv4, 16 bytes for IPv6) followed by the
 *    port as a 4-byte big-endian int, the same layout as NetworkUtil.socketAddress2Bytes; a file
 *    socket address is the path as a length-prefixed UTF-8 string (INT prefix)
 *  - a string: a length prefix in the given width followed by the UTF-8 bytes
 *  - a map: a length prefix in the given width followed by the Fory-serialized map bytes,
 *    supporting {@code Map<String, String>}, {@code Map<String, Integer>} and
 *    {@code Map<String, Long>}
 */
public final class BufferWriter {

    private BufferWriter() {
    }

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
        writeString(buffer, index, str, LengthPrefix.INT);
    }

    public static void writeString(Buffer buffer, int index, String str, LengthPrefix prefix) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(str, "str");
        Objects.requireNonNull(prefix, "prefix");

        byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
        writePrefixedBytes(buffer, index, bytes, prefix);
    }

    public static void writeStringMap(Buffer buffer, int index, Map<String, String> map) {
        writeStringMap(buffer, index, map, LengthPrefix.INT);
    }

    public static void writeStringMap(Buffer buffer, int index, Map<String, String> map, LengthPrefix prefix) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(prefix, "prefix");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeStringMap(map), prefix);
    }

    public static void writeIntegerMap(Buffer buffer, int index, Map<String, Integer> map) {
        writeIntegerMap(buffer, index, map, LengthPrefix.INT);
    }

    public static void writeIntegerMap(Buffer buffer, int index, Map<String, Integer> map, LengthPrefix prefix) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(prefix, "prefix");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeIntegerMap(map), prefix);
    }

    public static void writeLongMap(Buffer buffer, int index, Map<String, Long> map) {
        writeLongMap(buffer, index, map, LengthPrefix.INT);
    }

    public static void writeLongMap(Buffer buffer, int index, Map<String, Long> map, LengthPrefix prefix) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(prefix, "prefix");

        writePrefixedBytes(buffer, index, SerializeUtil.serializeLongMap(map), prefix);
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

    private static void writePrefixedBytes(Buffer buffer, int index, byte[] bytes, LengthPrefix prefix) {
        int prefixLength = prefix.write(buffer, index, bytes.length);
        buffer.put(index + prefixLength, bytes);
    }
}
