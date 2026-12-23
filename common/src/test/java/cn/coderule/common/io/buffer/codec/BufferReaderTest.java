package cn.coderule.common.io.buffer.codec;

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

public class BufferReaderTest {

    @Test
    public void readStringReturnsTheString() {
        String str = "héllo";

        for (LengthPrefix prefix : LengthPrefix.values()) {
            Buffer buffer = Buffers.allocate(64);
            BufferWriter.writeString(buffer, 3, str, prefix);

            String read = BufferReader.readString(buffer, 3, prefix);

            assertEquals(str, read, prefix + ": the string should round trip");
        }

        Buffer buffer = Buffers.allocate(32);
        BufferWriter.writeString(buffer, 0, str);
        String read = BufferReader.readString(buffer, 0);
        assertEquals(str, read, "the default prefix is INT");
    }

    @Test
    public void readBytesReturnsTheBytes() {
        Buffer buffer = Buffers.allocate(64);
        String str = "body";
        byte[] utf8 = str.getBytes(StandardCharsets.UTF_8);
        BufferWriter.writeString(buffer, 2, str, LengthPrefix.SHORT);

        byte[] read = BufferReader.readBytes(buffer, 2, LengthPrefix.SHORT);

        assertArrayEquals(utf8, read, "the bytes should round trip");
    }

    @Test
    public void writeAndReadStringMap() {
        Map<String, String> map = Map.of("name", "wolf", "version", "1.0.0");

        for (LengthPrefix prefix : LengthPrefix.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferWriter.writeStringMap(buffer, 3, map, prefix);

            Map<String, String> result = BufferReader.readStringMap(buffer, 3, prefix);

            assertEquals(map, result, prefix + ": the string map should round trip");
            assertEquals(0, buffer.position(), "the read should not move the cursor");
        }

        Buffer buffer = Buffers.allocate(256);
        BufferWriter.writeStringMap(buffer, 0, map);
        assertEquals(map, BufferReader.readStringMap(buffer, 0), "the default prefix is INT");
    }

    @Test
    public void writeAndReadIntegerMap() {
        Map<String, Integer> map = Map.of("one", 1, "two", 2);

        for (LengthPrefix prefix : LengthPrefix.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferWriter.writeIntegerMap(buffer, 3, map, prefix);

            Map<String, Integer> result = BufferReader.readIntegerMap(buffer, 3, prefix);

            assertEquals(map, result, prefix + ": the integer map should round trip");
            assertEquals(Integer.class, result.get("one").getClass());
        }

        Buffer buffer = Buffers.allocate(256);
        BufferWriter.writeIntegerMap(buffer, 0, map);
        assertEquals(map, BufferReader.readIntegerMap(buffer, 0), "the default prefix is INT");
    }

    @Test
    public void writeAndReadLongMap() {
        Map<String, Long> map = Map.of("one", 1L, "two", 2L);

        for (LengthPrefix prefix : LengthPrefix.values()) {
            Buffer buffer = Buffers.allocate(256);
            BufferWriter.writeLongMap(buffer, 3, map, prefix);

            Map<String, Long> result = BufferReader.readLongMap(buffer, 3, prefix);

            assertEquals(map, result, prefix + ": the long map should round trip");
            assertEquals(Long.class, result.get("one").getClass());
        }

        Buffer buffer = Buffers.allocate(256);
        BufferWriter.writeLongMap(buffer, 0, map);
        assertEquals(map, BufferReader.readLongMap(buffer, 0), "the default prefix is INT");
    }

    @Test
    public void writeMapWritesALengthPrefixedForyPayload() {
        Buffer buffer = Buffers.allocate(256);
        Map<String, String> map = Map.of("key", "value");

        BufferWriter.writeStringMap(buffer, 4, map, LengthPrefix.SHORT);

        int payloadLength = Short.toUnsignedInt(buffer.getShort(4));
        assertEquals(
            SerializeUtil.serializeStringMap(map).length,
            payloadLength,
            "a map should be a length prefix followed by the Fory payload"
        );
        assertEquals(map, BufferReader.readStringMap(buffer, 4, LengthPrefix.SHORT));
    }

    @Test
    public void readSocketAddressRoundTripsIpv4Ipv6AndFile() throws Exception {
        Buffer buffer = Buffers.allocate(64);

        SocketAddress ipv4 = new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 8080);
        BufferWriter.writeSocketAddress(buffer, 0, ipv4, SocketAddressType.IPV4);
        assertEquals(ipv4, BufferReader.readSocketAddress(buffer, 0, SocketAddressType.IPV4), "IPv4 should round trip");

        byte[] raw6 = new byte[16];
        for (int i = 0; i < raw6.length; i++) {
            raw6[i] = (byte) i;
        }
        SocketAddress ipv6 = new InetSocketAddress(InetAddress.getByAddress(raw6), 443);
        BufferWriter.writeSocketAddress(buffer, 0, ipv6, SocketAddressType.IPV6);
        assertEquals(ipv6, BufferReader.readSocketAddress(buffer, 0, SocketAddressType.IPV6), "IPv6 should round trip");

        UnixDomainSocketAddress file = UnixDomainSocketAddress.of("/tmp/wolf.sock");
        BufferWriter.writeSocketAddress(buffer, 0, file, SocketAddressType.FILE);
        SocketAddress readFile = BufferReader.readSocketAddress(buffer, 0, SocketAddressType.FILE);
        assertEquals(file, readFile, "the file address should round trip");
    }

    @Test
    public void readSocketAddressRefusesAuto() {
        Buffer buffer = Buffers.allocate(32);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferReader.readSocketAddress(buffer, 0, SocketAddressType.AUTO),
            "the wire format has no address type to auto detect"
        );
    }

    @Test
    public void readStringRefusesAMalformedLength() {
        Buffer intBuffer = Buffers.allocate(32);
        intBuffer.putInt(0, -1);
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferReader.readString(intBuffer, 0, LengthPrefix.INT),
            "a negative length is refused"
        );

        Buffer longBuffer = Buffers.allocate(32);
        longBuffer.putLong(0, Long.MAX_VALUE);
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferReader.readString(longBuffer, 0, LengthPrefix.LONG),
            "a length beyond int is refused"
        );
    }
}
