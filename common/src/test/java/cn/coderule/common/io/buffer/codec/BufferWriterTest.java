package cn.coderule.common.io.buffer.codec;

import cn.coderule.common.io.buffer.Buffer;
import cn.coderule.common.io.buffer.Buffers;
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

public class BufferWriterTest {

    private static byte[] bytes(Buffer buffer, int index, int length) {
        byte[] bytes = new byte[length];
        buffer.get(index, bytes);
        return bytes;
    }

    @Test
    public void writeSocketAddressEncodesIpv4() throws Exception {
        Buffer buffer = Buffers.allocate(16);
        InetAddress ipv4 = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});

        BufferWriter.writeSocketAddress(buffer, 3, new InetSocketAddress(ipv4, 8080));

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

        BufferWriter.writeSocketAddress(buffer, 5, new InetSocketAddress(ipv6, 443));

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
            () -> BufferWriter.writeSocketAddress(buffer, 0, ipv4, SocketAddressType.IPV6),
            "an IPv4 address is not encoded as IPv6"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferWriter.writeSocketAddress(buffer, 0, ipv6, SocketAddressType.IPV4),
            "an IPv6 address is not encoded as IPv4"
        );
    }

    @Test
    public void writeSocketAddressRefusesUnresolvedAndForeignAddresses() {
        Buffer buffer = Buffers.allocate(32);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferWriter.writeSocketAddress(buffer, 0, InetSocketAddress.createUnresolved("example.com", 80)),
            "an unresolved address is refused"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferWriter.writeSocketAddress(buffer, 0, new SocketAddress() {
            }),
            "an unsupported address is refused"
        );
    }

    @Test
    public void writeSocketAddressEncodesAFileAddress() {
        Buffer buffer = Buffers.allocate(64);
        UnixDomainSocketAddress address = UnixDomainSocketAddress.of("/tmp/wolf.sock");
        byte[] path = "/tmp/wolf.sock".getBytes(StandardCharsets.UTF_8);

        BufferWriter.writeSocketAddress(buffer, 2, address);

        byte[] expected = new byte[4 + path.length];
        expected[0] = 0;
        expected[1] = 0;
        expected[2] = 0;
        expected[3] = (byte) path.length;
        System.arraycopy(path, 0, expected, 4, path.length);
        assertArrayEquals(expected, bytes(buffer, 2, expected.length), "a file address should be the path with an INT length prefix");
    }

    @Test
    public void writeStringPrefixesTheUtf8LengthInThePrefix() {
        String str = "héllo";
        byte[] utf8 = str.getBytes(StandardCharsets.UTF_8);
        assertEquals(6, utf8.length, "the test string should be 6 UTF-8 bytes");

        Buffer byteBuffer = Buffers.allocate(32);
        BufferWriter.writeString(byteBuffer, 0, str, LengthPrefix.BYTE);
        assertEquals(6, byteBuffer.get(0), "BYTE prefix");
        assertArrayEquals(utf8, bytes(byteBuffer, 1, utf8.length), "BYTE payload");

        Buffer shortBuffer = Buffers.allocate(32);
        BufferWriter.writeString(shortBuffer, 0, str, LengthPrefix.SHORT);
        assertEquals(6, shortBuffer.getShort(0), "SHORT prefix");
        assertArrayEquals(utf8, bytes(shortBuffer, 2, utf8.length), "SHORT payload");

        Buffer intBuffer = Buffers.allocate(32);
        BufferWriter.writeString(intBuffer, 0, str, LengthPrefix.INT);
        assertEquals(6, intBuffer.getInt(0), "INT prefix");
        assertArrayEquals(utf8, bytes(intBuffer, 4, utf8.length), "INT payload");

        Buffer longBuffer = Buffers.allocate(32);
        BufferWriter.writeString(longBuffer, 0, str, LengthPrefix.LONG);
        assertEquals(6L, longBuffer.getLong(0), "LONG prefix");
        assertArrayEquals(utf8, bytes(longBuffer, 8, utf8.length), "LONG payload");
    }

    @Test
    public void writeStringRefusesALengthThatDoesNotFitThePrefix() {
        Buffer buffer = Buffers.allocate(1024);
        String large = "a".repeat(256);

        assertThrows(
            IllegalArgumentException.class,
            () -> BufferWriter.writeString(buffer, 0, large, LengthPrefix.BYTE),
            "a length over 255 does not fit in a BYTE"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> BufferWriter.writeString(buffer, 0, "a".repeat(0x10000), LengthPrefix.SHORT),
            "a length over 65535 does not fit in a SHORT"
        );
    }

    @Test
    public void writeMapRejectsNullMap() {
        Buffer buffer = Buffers.allocate(64);

        assertThrows(NullPointerException.class, () -> BufferWriter.writeStringMap(buffer, 0, null));
    }
}
