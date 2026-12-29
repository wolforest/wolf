package cn.coderule.common.util.net;

import org.junit.jupiter.api.Test;

import com.google.common.net.HostAndPort;
import java.math.BigInteger;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class NetworkUtilTest {

    @Test
    public void toSocketAddressRefusesAnAddressWithoutPort() {
        // a missing port is a caller error, not an out-of-bounds string
        assertThrows(IllegalArgumentException.class, () -> NetworkUtil.toSocketAddress("localhost"),
            "an address without a port is refused with IllegalArgumentException");

        InetSocketAddress address = (InetSocketAddress) NetworkUtil.toSocketAddress("127.0.0.1:8080");
        assertEquals(8080, address.getPort());
        assertEquals("127.0.0.1", address.getAddress().getHostAddress());
    }

    @Test
    public void socketAddress2BytesEncodesIpv4AndIpv6() throws Exception {
        InetAddress ipv4 = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});
        byte[] bytes4 = NetworkUtil.socketAddress2Bytes(new InetSocketAddress(ipv4, 8080));

        assertArrayEquals(
            new byte[] {127, 0, 0, 1, 0, 0, 0x1F, (byte) 0x90},
            bytes4,
            "an IPv4 address should be 4 address bytes plus a 4-byte big-endian port"
        );

        byte[] raw6 = new byte[16];
        for (int i = 0; i < raw6.length; i++) {
            raw6[i] = (byte) i;
        }
        InetAddress ipv6 = InetAddress.getByAddress(raw6);
        byte[] bytes6 = NetworkUtil.socketAddress2Bytes(new InetSocketAddress(ipv6, 443));

        byte[] expected6 = new byte[20];
        System.arraycopy(raw6, 0, expected6, 0, 16);
        expected6[16] = 0;
        expected6[17] = 0;
        expected6[18] = 0x01;
        expected6[19] = (byte) 0xBB;
        assertArrayEquals(expected6, bytes6, "an IPv6 address should be 16 address bytes plus a 4-byte big-endian port");
    }

    @Test
    public void socketAddress2BytesRefusesUnresolvedAndForeignAddresses() {
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.socketAddress2Bytes(InetSocketAddress.createUnresolved("example.com", 80)),
            "an unresolved address is refused with IllegalArgumentException"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.socketAddress2Bytes(null),
            "a missing or non-inet address is refused with IllegalArgumentException"
        );
    }

    @Test
    public void bytes2SocketAddressRoundTripsIpv4AndIpv6() throws Exception {
        InetAddress ipv4 = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});
        InetSocketAddress v4 = new InetSocketAddress(ipv4, 8080);
        assertEquals(
            v4,
            NetworkUtil.bytes2SocketAddress(NetworkUtil.socketAddress2Bytes(v4)),
            "IPv4 should round trip"
        );

        byte[] raw6 = new byte[16];
        for (int i = 0; i < raw6.length; i++) {
            raw6[i] = (byte) (i + 16);
        }
        InetSocketAddress v6 = new InetSocketAddress(InetAddress.getByAddress(raw6), 443);
        assertEquals(
            v6,
            NetworkUtil.bytes2SocketAddress(NetworkUtil.socketAddress2Bytes(v6)),
            "IPv6 should round trip"
        );
    }

    @Test
    public void bytes2SocketAddressRefusesMalformedInput() {
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.bytes2SocketAddress(new byte[7]),
            "lengths other than 8 and 20 are refused"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.bytes2SocketAddress(new byte[21]),
            "lengths other than 8 and 20 are refused"
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.bytes2SocketAddress(null),
            "a missing array is refused"
        );
        // the port occupies the full int: anything above 0xFFFF is out of range
        byte[] badPort = new byte[] {127, 0, 0, 1, 0x00, 0x01, 0x00, 0x00};
        assertThrows(
            IllegalArgumentException.class,
            () -> NetworkUtil.bytes2SocketAddress(badPort),
            "a port out of range is refused"
        );
    }

    @Test
    public void portAvailability() throws Exception {
        int free = NetworkUtil.getUsableLocalPort();

        assertTrue(free > 0);
        assertTrue(NetworkUtil.isUsableLocalPort(free), "a freshly found port binds");

        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            assertFalse(NetworkUtil.isUsableLocalPort(socket.getLocalPort()), "a bound port is not usable");
        }
    }

    @Test
    public void ensurePortFreeProbesExclusively() throws Exception {
        int free = NetworkUtil.getUsableLocalPort();
        NetworkUtil.ensurePortFree(free); // a freshly released port passes the probe

        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            int bound = socket.getLocalPort();
            BindException e = assertThrows(BindException.class, () -> NetworkUtil.ensurePortFree(bound),
                "a port with a live listener fails the probe");
            assertTrue(e.getMessage().contains(String.valueOf(bound)), "the message names the port");
        }
    }
}
