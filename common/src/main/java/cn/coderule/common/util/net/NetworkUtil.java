package cn.coderule.common.util.net;

import cn.coderule.common.util.lang.system.SystemUtil;
import cn.hutool.core.net.NetUtil;
import io.netty.channel.Channel;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.nio.channels.Selector;
import java.nio.channels.spi.SelectorProvider;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * Network utilities: local address discovery, {@code host:port} parsing, and the
 * wire encoding of socket addresses.
 */
@Slf4j
public class NetworkUtil {

    /** raw address length of an IPv4/IPv6 address, in bytes */
    private static final int IPV4_LENGTH = 4;
    private static final int IPV6_LENGTH = 16;
    /** port part of the socket address encoding, a 4-byte big-endian int */
    private static final int PORT_LENGTH = Integer.BYTES;

    /**
     * The first IPv4 address found on an up, non-loopback interface, falling back to
     * the loopback address of this host.
     */
    public static String getLocalIP() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements(); ) {
                NetworkInterface item = e.nextElement();
                if (item.isLoopback() || !item.isUp()) {
                    continue;
                }

                for (InterfaceAddress address : item.getInterfaceAddresses()) {
                    if (address.getAddress() instanceof Inet4Address inet4Address) {
                        return inet4Address.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (SocketException | UnknownHostException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * The preferred local address: the first IPv4 address that is not loopback-like,
     * else the first IPv6 address, else the address of localhost; {@code null} when
     * enumeration fails.
     */
    public static String getLocalAddress() {
        try {
            ArrayList<String> ipv4Result = new ArrayList<>();
            ArrayList<String> ipv6Result = new ArrayList<>();
            collectAddresses(ipv4Result, ipv6Result);

            if (!ipv4Result.isEmpty()) {
                return selectIPv4(ipv4Result);
            }
            if (!ipv6Result.isEmpty()) {
                return ipv6Result.getFirst();
            }

            // if no usable address was found, fall back to localhost
            return getLocalHost();
        } catch (Exception e) {
            log.error("Failed to obtain local address", e);
            return null;
        }
    }

    /** The normalized address of localhost, IPv6 literals wrapped in brackets. */
    public static String getLocalHost() throws UnknownHostException {
        return normalizeHostAddress(InetAddress.getLocalHost());
    }

    /**
     * Picks the best IPv4 candidate: the first one outside the loopback, link-local
     * zero and home-network ranges, falling back to the last candidate.
     */
    private static String selectIPv4(List<String> candidates) {
        for (String ip : candidates) {
            if (!ip.startsWith("127.0") && !ip.startsWith("192.168") && !ip.startsWith("0.")) {
                return ip;
            }
        }
        return candidates.isEmpty() ? null : candidates.getLast();
    }

    /**
     * Collects the addresses of every physical, up interface into the two result
     * lists, skipping bridges, virtual and point-to-point interfaces and loopback
     * addresses. IPv6 addresses are bracketed by {@link #normalizeHostAddress}.
     */
    private static void collectAddresses(List<String> ipv4Result, List<String> ipv6Result) throws SocketException {
        Enumeration<NetworkInterface> enumeration = NetworkInterface.getNetworkInterfaces();
        while (enumeration.hasMoreElements()) {
            NetworkInterface nif = enumeration.nextElement();
            if (isBridge(nif) || nif.isVirtual() || nif.isPointToPoint() || !nif.isUp()) {
                continue;
            }

            collectInterfaceAddresses(nif, ipv4Result, ipv6Result);
        }
    }

    /** Appends the non-loopback addresses of one interface: IPv4 plain, IPv6 bracketed. */
    private static void collectInterfaceAddresses(NetworkInterface network, List<String> ipv4Result, List<String> ipv6Result) {
        Enumeration<InetAddress> addresses = network.getInetAddresses();
        while (addresses.hasMoreElements()) {
            InetAddress address = addresses.nextElement();
            if (address.isLoopbackAddress()) {
                continue;
            }

            if (address instanceof Inet6Address) {
                ipv6Result.add(normalizeHostAddress(address));
            } else {
                ipv4Result.add(normalizeHostAddress(address));
            }
        }
    }

    /** The host address of {@code localHost}, with IPv6 literals wrapped in brackets. */
    public static String normalizeHostAddress(final InetAddress localHost) {
        if (localHost instanceof Inet6Address) {
            return "[" + localHost.getHostAddress() + "]";
        }
        return localHost.getHostAddress();
    }

    /** Linux only: whether sysfs marks this interface as a bridge. */
    private static boolean isBridge(NetworkInterface network) {
        if (!SystemUtil.isLinux()) {
            return false;
        }

        try {
            String path = "/sys/class/net/" + network.getName() + "/bridge";
            File bridgeMarker = new File(path);
            return bridgeMarker.exists();
        } catch (SecurityException e) {
            // sysfs not readable
            return false;
        }
    }

    /**
     * Parses a {@code host:port} string into a resolved socket address.
     *
     * @throws IllegalArgumentException if the string carries no port
     */
    public static SocketAddress toSocketAddress(final String addr) {
        int colon = addr.lastIndexOf(":");
        if (colon < 0) {
            throw new IllegalArgumentException("address without a port: " + addr);
        }

        String host = addr.substring(0, colon);
        String port = addr.substring(colon + 1);
        return new InetSocketAddress(host, Integer.parseInt(port));
    }

    /** Formats an inet socket address as {@code ip:port}. */
    public static String toString(final SocketAddress addr) {
        InetSocketAddress inetSocketAddress = (InetSocketAddress) addr;
        return inetSocketAddress.getAddress().getHostAddress() + ":" + inetSocketAddress.getPort();
    }

    /**
     * Encodes an inet socket address: the raw IP address (4 bytes for IPv4, 16 bytes for IPv6)
     * followed by the port as a 4-byte big-endian int, 8 or 20 bytes in all. The scope id of a
     * link-local IPv6 address is not part of the encoded form.
     *
     * @param socketAddress an {@link InetSocketAddress} whose address is resolved
     * @return the 8 bytes for an IPv4 address, the 20 bytes for an IPv6 address
     * @throws IllegalArgumentException if the address is not an inet socket address, or is
     *                                  unresolved
     */
    public static byte[] socketAddress2Bytes(SocketAddress socketAddress) {
        if (!(socketAddress instanceof InetSocketAddress inetSocketAddress)) {
            throw new IllegalArgumentException("not an inet socket address: " + socketAddress);
        }
        InetAddress address = inetSocketAddress.getAddress();
        if (address == null) {
            throw new IllegalArgumentException("unresolved socket address: " + socketAddress);
        }

        byte[] ip = address.getAddress();
        return ByteBuffer.allocate(ip.length + PORT_LENGTH)
            .put(ip)
            .putInt(inetSocketAddress.getPort())
            .array();
    }

    /**
     * Decodes the bytes written by {@link #socketAddress2Bytes(SocketAddress)}: the raw IP
     * address (4 bytes for IPv4, 16 bytes for IPv6) followed by the port as a 4-byte big-endian
     * int, so 8 or 20 bytes in all.
     *
     * @param bytes the 8 bytes of an IPv4 address, or the 20 bytes of an IPv6 address
     * @return the socket address the bytes encode
     * @throws IllegalArgumentException if the length is not 8 or 20, or the port is out of range
     */
    public static SocketAddress bytes2SocketAddress(byte[] bytes) {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes must be set");
        }
        if (bytes.length != IPV4_LENGTH + PORT_LENGTH && bytes.length != IPV6_LENGTH + PORT_LENGTH) {
            throw new IllegalArgumentException("illegal socket address bytes, length: " + bytes.length);
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        byte[] ip = new byte[bytes.length - PORT_LENGTH];
        buffer.get(ip);
        int port = buffer.getInt();
        if (port < 0 || port > 0xFFFF) {
            throw new IllegalArgumentException("port out of range: " + port);
        }

        try {
            return new InetSocketAddress(InetAddress.getByAddress(ip), port);
        } catch (UnknownHostException e) {
            // unreachable: the length of ip is 4 or 16, checked above
            throw new IllegalArgumentException("illegal ip bytes", e);
        }
    }

    /** Normalizes a {@code host:port} string to its resolved {@code ip:port} form. */
    public static String toIpString(final String addr) {
        return toString(toSocketAddress(addr));
    }

    /** Parses a dotted IPv4 string into its 32-bit representation. */
    public static int ipToInt(String ip) {
        String[] octets = ip.split("\\.");
        return (Integer.parseInt(octets[0]) << 24)
            | (Integer.parseInt(octets[1]) << 16)
            | (Integer.parseInt(octets[2]) << 8)
            | Integer.parseInt(octets[3]);
    }

    /** Whether an IPv4 address falls inside the given CIDR block. */
    public static boolean ipInCIDR(String ip, String cidr) {
        String[] network = cidr.split("/");
        int prefixLength = Integer.parseInt(network[1]);
        int mask = 0xFFFFFFFF << (32 - prefixLength);

        return (ipToInt(ip) & mask) == (ipToInt(network[0]) & mask);
    }

    /**
     * The {@code ip:port} part of a socket address's {@code toString()} — the JDK renders
     * an {@link InetSocketAddress} as {@code hostName/ip:port}; other addresses pass
     * through unchanged. An empty string for {@code null}.
     */
    public static String getAddress(SocketAddress socketAddress) {
        if (socketAddress == null) {
            return "";
        }

        final String addr = socketAddress.toString();
        int index = addr.lastIndexOf("/");
        return (index != -1) ? addr.substring(index + 1) : addr;
    }

    /** The port of an inet socket address, {@code -1} for anything else. */
    public static Integer getPort(SocketAddress socketAddress) {
        if (socketAddress instanceof InetSocketAddress inetSocketAddress) {
            return inetSocketAddress.getPort();
        }
        return -1;
    }

    /** Replaces the port of a {@code host:port} string. */
    public static String replacePort(String address, int port) {
        return getHostAndPort(address)[0] + ":" + port;
    }

    /** The host part of a {@code host:port} string; the whole string when it carries no port. */
    public static String getHost(String address) {
        return getHostAndPort(address)[0];
    }

    /**
     * Splits a {@code host:port} string at the last colon; a single-element array when
     * it carries no port.
     */
    public static String[] getHostAndPort(String address) {
        int colon = address.lastIndexOf(":");
        return colon < 0
            ? new String[]{address}
            : new String[]{address.substring(0, colon), address.substring(colon + 1)};
    }

    /** The bound local {@code ip:port} of a channel; empty while it has no local address. */
    public static String getLocalAddr(final Channel channel) {
        return getAddress(channel.localAddress());
    }

    /** Whether an IPv4 address is in a private or loopback range. */
    public static boolean isInternalIP(byte[] ip) {
        if (ip.length != IPV4_LENGTH) {
            throw new RuntimeException("illegal ipv4 bytes");
        }

        // 10.0.0.0~10.255.255.255
        // 172.16.0.0~172.31.255.255
        // 192.168.0.0~192.168.255.255
        // 127.0.0.0~127.255.255.255
        return switch (ip[0]) {
            case (byte) 10, (byte) 127 -> true;
            case (byte) 172 -> ip[1] >= (byte) 16 && ip[1] <= (byte) 31;
            case (byte) 192 -> ip[1] == (byte) 168;
            default -> false;
        };
    }

    /** Formats 4 raw bytes as a dotted IPv4 string; {@code null} for a wrong length. */
    public static String ipToIPv4Str(byte[] ip) {
        if (ip.length != IPV4_LENGTH) {
            return null;
        }
        return (ip[0] & 0xFF) + "." + (ip[1] & 0xFF) + "." + (ip[2] & 0xFF) + "." + (ip[3] & 0xFF);
    }

    /**
     * Formats 16 raw bytes as a full lowercase IPv6 string ({@code xx:xx:...}, eight groups
     * of two bytes, no run compression); {@code null} for a wrong length.
     */
    public static String ipToIPv6Str(byte[] ip) {
        if (ip.length != IPV6_LENGTH) {
            return null;
        }

        StringBuilder sb = new StringBuilder(39);
        for (int i = 0; i < ip.length; i++) {
            if (i > 0 && i % 2 == 0) {
                sb.append(":");
            }
            sb.append(Character.forDigit((ip[i] >> 4) & 0xF, 16));
            sb.append(Character.forDigit(ip[i] & 0xF, 16));
        }
        return sb.toString();
    }

    /** Whether an IPv6 address is site-local, link-local, loopback or the wildcard address. */
    public static boolean isInternalV6IP(InetAddress inetAddr) {
        // fec0:xx:xx... / fe80:xx:xx... / ::1 / ::
        return inetAddr.isAnyLocalAddress()
            || inetAddr.isLinkLocalAddress()
            || inetAddr.isLoopbackAddress()
            || inetAddr.isSiteLocalAddress();
    }

    /** Opens a selector, preferring the epoll provider on Linux. */
    public static Selector openSelector() throws IOException {
        if (SystemUtil.isLinux()) {
            Selector epollSelector = openLinuxSelector();
            if (epollSelector != null) {
                return epollSelector;
            }
        }
        return Selector.open();
    }

    /**
     * Opens an epoll selector through {@code sun.nio.ch.EPollSelectorProvider};
     * {@code null} when the platform or JVM does not offer it.
     */
    public static Selector openLinuxSelector() {
        try {
            Class<?> providerClazz = Class.forName("sun.nio.ch.EPollSelectorProvider");
            Method method = providerClazz.getMethod("provider");
            SelectorProvider selectorProvider = (SelectorProvider) method.invoke(null);
            if (selectorProvider != null) {
                return selectorProvider.openSelector();
            }
        } catch (ClassNotFoundException e) {
            // not a JVM with sun.nio.ch.EPollSelectorProvider
        } catch (Exception e) {
            log.warn("Open epoll Selector for Linux platform exception", e);
        }
        return null;
    }

    // ---------- hutool thin wrappers: NetUtil ----------

    /** true when a server socket can bind the port right now */
    public static boolean isUsableLocalPort(int port) {
        return NetUtil.isUsableLocalPort(port);
    }

    /** a port that is free right now */
    public static int getUsableLocalPort() {
        return NetUtil.getUsableLocalPort();
    }

}
