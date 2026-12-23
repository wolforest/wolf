package cn.coderule.common.io.buffer.util;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.Buffers;
import cn.coderule.common.util.io.codec.SerializeUtil;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnixDomainSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class BufferUtilTest {

    private static byte[] bytes(Buffer buffer, int index, int length) {
        byte[] bytes = new byte[length];
        buffer.get(index, bytes);
        return bytes;
    }

    @Test
    public void writeSocketAddressEncodesIpv4() throws Exception {
        Buffer buffer = Buffers.allocate(16);
        InetAddress ipv4 = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});

        BufferUtil.writeSocketAddress(buffer, 3, new InetSocketAddress(ipv4, 8080));

        assertArrayEquals(
            new byte[] {127, 0, 0, 1, 0, 0, 0x1F, (byte) 0x90},
            bytes(buffer, 3, 8),
            "an IPv4 address should be 4 address bytes plus a 4-byte big-endian port"
        );
        assertEquals(0, buffer.position(), "the write should not move the cursor");
    }

    @Test
    public void writeSocketAddressEncodesIpv6() throws Exception {
        Buffer buffer = Buffers.allocate(32);
        byte[] raw6 = new byte[16];
        for (int i = 0; i < raw6.length; i++) {
            raw6[i] = (byte) i;
        }
        InetAddress ipv6 = InetAddress.getByAddress(raw6);

        BufferUtil.writeSocketAddress(buffer, 5, new InetSocketAddress(ipv6, 443));

        byte[] expected = new byte[20];
        System.arraycopy(raw6, 0, expected, 0, 16);
        expected[16] = 0;
        expected[17] = 0;
        expected[18] = 0x01;
        expected[19] = (byte) 0xBB;
        assertArrayEquals(expected, bytes(buffer, 5, 20), "an IPv6 address should be 16 address bytes plus a 4-byte big-endian port");
    }

    @Test
    public void writeSocketAddressRefusesATypeMismatch() throws Exception {
        Buffer buffer = Buffers.allocate(32);
        SocketAddress ipv4 = new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 8080);
        SocketAddress ipv6 = new InetSocketAddress(
            InetAddress.getByAddress(new byte[16]), 8080);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeSocketAddress(buffer, 0, ipv4, SocketAddressType.IPV6),
            "an IPv4 address is not encoded as IPv6"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeSocketAddress(buffer, 0, ipv6, SocketAddressType.IPV4),
            "an IPv6 address is not encoded as IPv4"
        );
    }

    @Test
    public void writeSocketAddressRefusesUnresolvedAndForeignAddresses() {
        Buffer buffer = Buffers.allocate(32);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeSocketAddress(buffer, 0, InetSocketAddress.createUnresolved("example.com", 80)),
            "an unresolved address is refused"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeSocketAddress(buffer, 0, new SocketAddress() {
            }),
            "an unsupported address is refused"
        );
    }

    @Test
    public void writeSocketAddressEncodesAFileAddress() {
        Buffer buffer = Buffers.allocate(64);
        UnixDomainSocketAddress address = UnixDomainSocketAddress.of("/tmp/wolf.sock");
        byte[] path = "/tmp/wolf.sock".getBytes(StandardCharsets.UTF_8);

        BufferUtil.writeSocketAddress(buffer, 2, address);

        byte[] expected = new byte[4 + path.length];
        expected[0] = 0;
        expected[1] = 0;
        expected[2] = 0;
        expected[3] = (byte) path.length;
        System.arraycopy(path, 0, expected, 4, path.length);
        assertArrayEquals(expected, bytes(buffer, 2, expected.length), "a file address should be the path with an INT length prefix");
    }

    @Test
    public void writeStringPrefixesTheUtf8LengthInTheUnit() {
        String str = "héllo";
        byte[] utf8 = str.getBytes(StandardCharsets.UTF_8);
        assertEquals(6, utf8.length, "the test string should be 6 UTF-8 bytes");

        Buffer byteBuffer = Buffers.allocate(32);
        BufferUtil.writeString(byteBuffer, 0, str, LengthUnit.BYTE);
        assertEquals(6, byteBuffer.get(0), "BYTE prefix");
        assertArrayEquals(utf8, bytes(byteBuffer, 1, utf8.length), "BYTE payload");

        Buffer shortBuffer = Buffers.allocate(32);
        BufferUtil.writeString(shortBuffer, 0, str, LengthUnit.SHORT);
        assertEquals(6, shortBuffer.getShort(0), "SHORT prefix");
        assertArrayEquals(utf8, bytes(shortBuffer, 2, utf8.length), "SHORT payload");

        Buffer intBuffer = Buffers.allocate(32);
        BufferUtil.writeString(intBuffer, 0, str, LengthUnit.INT);
        assertEquals(6, intBuffer.getInt(0), "INT prefix");
        assertArrayEquals(utf8, bytes(intBuffer, 4, utf8.length), "INT payload");

        Buffer longBuffer = Buffers.allocate(32);
        BufferUtil.writeString(longBuffer, 0, str, LengthUnit.LONG);
        assertEquals(6L, longBuffer.getLong(0), "LONG prefix");
        assertArrayEquals(utf8, bytes(longBuffer, 8, utf8.length), "LONG payload");
    }

    @Test
    public void writeStringRefusesALengthThatDoesNotFitTheUnit() {
        Buffer buffer = Buffers.allocate(1024);
        String large = "a".repeat(256);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeString(buffer, 0, large, LengthUnit.BYTE),
            "a length over 255 does not fit in a BYTE"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.writeString(buffer, 0, "a".repeat(0x10000), LengthUnit.SHORT),
            "a length over 65535 does not fit in a SHORT"
        );
    }

    @Test
    public void writeBytesWritesTheSameAsWriteString() {
        String str = "topic";
        Buffer stringBuffer = Buffers.allocate(32);
        Buffer bytesBuffer = Buffers.allocate(32);

        BufferUtil.writeString(stringBuffer, 0, str);
        BufferUtil.writeBytes(bytesBuffer, 0, str);

        assertArrayEquals(
            bytes(stringBuffer, 0, stringBuffer.capacity()),
            bytes(bytesBuffer, 0, bytesBuffer.capacity()),
            "writeBytes should encode like writeString with the INT prefix"
        );
    }

    @Test
    public void readStringReturnsTheString() {
        String str = "héllo";

        for (LengthUnit unit : LengthUnit.values()) {
            Buffer buffer = Buffers.allocate(64);
            BufferUtil.writeString(buffer, 3, str, unit);

            String read = BufferUtil.readString(buffer, 3, unit);

            assertEquals(str, read, unit + ": the string should round trip");
        }

        Buffer buffer = Buffers.allocate(32);
        BufferUtil.writeString(buffer, 0, str);
        String read = BufferUtil.readString(buffer, 0);
        assertEquals(str, read, "the default unit is INT");
    }

    @Test
    public void readBytesReturnsTheBytes() {
        Buffer buffer = Buffers.allocate(64);
        String str = "body";
        byte[] utf8 = str.getBytes(StandardCharsets.UTF_8);
        BufferUtil.writeString(buffer, 2, str, LengthUnit.SHORT);

        byte[] read = BufferUtil.readBytes(buffer, 2, LengthUnit.SHORT);

        assertArrayEquals(utf8, read, "the bytes should round trip");
    }

    @Test
    public void writeAndReadStringMap() {
        Map<String, String> map = Map.of("name", "wolf", "version", "1.0.0");

        for (LengthUnit unit : LengthUnit.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferUtil.writeStringMap(buffer, 3, map, unit);

            Map<String, String> result = BufferUtil.readStringMap(buffer, 3, unit);

            assertEquals(map, result, unit + ": the string map should round trip");
            assertEquals(0, buffer.position(), "the read should not move the cursor");
        }

        Buffer buffer = Buffers.allocate(256);
        BufferUtil.writeStringMap(buffer, 0, map);
        assertEquals(map, BufferUtil.readStringMap(buffer, 0), "the default unit is INT");
    }

    @Test
    public void writeAndReadIntegerMap() {
        Map<String, Integer> map = Map.of("one", 1, "two", 2);

        for (LengthUnit unit : LengthUnit.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferUtil.writeIntegerMap(buffer, 3, map, unit);

            Map<String, Integer> result = BufferUtil.readIntegerMap(buffer, 3, unit);

            assertEquals(map, result, unit + ": the integer map should round trip");
            assertEquals(Integer.class, result.get("one").getClass());
        }

        Buffer buffer = Buffers.allocate(256);
        BufferUtil.writeIntegerMap(buffer, 0, map);
        assertEquals(map, BufferUtil.readIntegerMap(buffer, 0), "the default unit is INT");
    }

    @Test
    public void writeAndReadLongMap() {
        Map<String, Long> map = Map.of("one", 1L, "two", 2L);

        for (LengthUnit unit : LengthUnit.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferUtil.writeLongMap(buffer, 3, map, unit);

            Map<String, Long> result = BufferUtil.readLongMap(buffer, 3, unit);

            assertEquals(map, result, unit + ": the long map should round trip");
            assertEquals(Long.class, result.get("one").getClass());
        }

        Buffer buffer = Buffers.allocate(256);
        BufferUtil.writeLongMap(buffer, 0, map);
        assertEquals(map, BufferUtil.readLongMap(buffer, 0), "the default unit is INT");
    }

    @Test
    public void writeMapWritesALengthPrefixedForyPayload() {
        Buffer buffer = Buffers.allocate(256);
        Map<String, String> map = Map.of("key", "value");

        BufferUtil.writeStringMap(buffer, 4, map, LengthUnit.SHORT);

        int payloadLength = Short.toUnsignedInt(buffer.getShort(4));
        assertEquals(
            SerializeUtil.serializeStringMap(map).length,
            payloadLength,
            "a map should be a length prefix followed by the Fory payload"
        );
        assertEquals(map, BufferUtil.readStringMap(buffer, 4, LengthUnit.SHORT));
    }

    @Test
    public void writeMapRejectsNullMap() {
        Buffer buffer = Buffers.allocate(64);

        assertThrows(NullPointerException.class, () -> BufferUtil.writeStringMap(buffer, 0, null));
    }

    @Test
    public void readSocketAddressRoundTripsIpv4Ipv6AndFile() throws Exception {
        Buffer buffer = Buffers.allocate(64);

        SocketAddress ipv4 = new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 8080);
        BufferUtil.writeSocketAddress(buffer, 0, ipv4, SocketAddressType.IPV4);
        assertEquals(ipv4, BufferUtil.readSocketAddress(buffer, 0, SocketAddressType.IPV4), "IPv4 should round trip");

        byte[] raw6 = new byte[16];
        for (int i = 0; i < raw6.length; i++) {
            raw6[i] = (byte) i;
        }
        SocketAddress ipv6 = new InetSocketAddress(InetAddress.getByAddress(raw6), 443);
        BufferUtil.writeSocketAddress(buffer, 0, ipv6, SocketAddressType.IPV6);
        assertEquals(ipv6, BufferUtil.readSocketAddress(buffer, 0, SocketAddressType.IPV6), "IPv6 should round trip");

        UnixDomainSocketAddress file = UnixDomainSocketAddress.of("/tmp/wolf.sock");
        BufferUtil.writeSocketAddress(buffer, 0, file, SocketAddressType.FILE);
        SocketAddress readFile = BufferUtil.readSocketAddress(buffer, 0, SocketAddressType.FILE);
        assertEquals(file, readFile, "the file address should round trip");
    }

    @Test
    public void readSocketAddressRefusesAuto() {
        Buffer buffer = Buffers.allocate(32);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.readSocketAddress(buffer, 0, SocketAddressType.AUTO),
            "the wire format has no address type to auto detect"
        );
    }

    @Test
    public void readStringRefusesAMalformedLength() {
        Buffer intBuffer = Buffers.allocate(32);
        intBuffer.putInt(0, -1);
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.readString(intBuffer, 0, LengthUnit.INT),
            "a negative length is refused"
        );

        Buffer longBuffer = Buffers.allocate(32);
        longBuffer.putLong(0, Long.MAX_VALUE);
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferUtil.readString(longBuffer, 0, LengthUnit.LONG),
            "a length beyond int is refused"
        );
    }

}
