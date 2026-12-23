package cn.coderule.common.io.buffer.codec;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.util.io.codec.SerializeUtil;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnknownHostException;
import java.net.UnixDomainSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

/**
 * Reads the wire values written by {@link BufferWriter} from a {@link Buffer} at an absolute
 * index, leaving the cursor of the buffer untouched.
 */
public final class BufferReader {

    private BufferReader() {
    }

    /**
     * Reads the socket address written by {@link BufferWriter#writeSocketAddress(Buffer, int,
     * SocketAddress, SocketAddressType)}.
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
            case FILE -> UnixDomainSocketAddress.of(readString(buffer, index, LengthPrefix.INT));
            case AUTO -> throw new IllegalArgumentException(
                "the wire format has no address type: pass IPV4, IPV6 or FILE");
        };
    }

    public static String readString(Buffer buffer, int index) {
        return readString(buffer, index, LengthPrefix.INT);
    }

    public static String readString(Buffer buffer, int index, LengthPrefix prefix) {
        return new String(readBytes(buffer, index, prefix), StandardCharsets.UTF_8);
    }

    public static byte[] readBytes(Buffer buffer, int index) {
        return readBytes(buffer, index, LengthPrefix.INT);
    }

    public static byte[] readBytes(Buffer buffer, int index, LengthPrefix prefix) {
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(prefix, "prefix");

        int length = prefix.read(buffer, index);
        byte[] bytes = new byte[length];
        buffer.get(index + prefix.size(), bytes);
        return bytes;
    }

    public static Map<String, String> readStringMap(Buffer buffer, int index) {
        return readStringMap(buffer, index, LengthPrefix.INT);
    }

    public static Map<String, String> readStringMap(Buffer buffer, int index, LengthPrefix prefix) {
        return SerializeUtil.deserializeStringMap(readBytes(buffer, index, prefix));
    }

    public static Map<String, Integer> readIntegerMap(Buffer buffer, int index) {
        return readIntegerMap(buffer, index, LengthPrefix.INT);
    }

    public static Map<String, Integer> readIntegerMap(Buffer buffer, int index, LengthPrefix prefix) {
        return SerializeUtil.deserializeIntegerMap(readBytes(buffer, index, prefix));
    }

    public static Map<String, Long> readLongMap(Buffer buffer, int index) {
        return readLongMap(buffer, index, LengthPrefix.INT);
    }

    public static Map<String, Long> readLongMap(Buffer buffer, int index, LengthPrefix prefix) {
        return SerializeUtil.deserializeLongMap(readBytes(buffer, index, prefix));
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
}
