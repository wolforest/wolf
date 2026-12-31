package cn.coderule.common.util.net;

import cn.coderule.common.util.lang.system.SystemUtil;
import cn.hutool.core.net.NetUtil;
import com.google.common.net.HostAndPort;
import com.google.common.net.InetAddresses;
import io.netty.channel.Channel;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.net.BindException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.channels.spi.SelectorProvider;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * Network utilities: local address and MAC discovery, IPv4/IPv6 literal parsing and
 * formatting, {@code host:port} handling, the wire encoding of socket addresses,
 * reachability and port probing, and bounded non-blocking handshake IO.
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

    /** The host address of {@code localHost}, with IPv6 literals wrapped in brackets. */
    public static String normalizeHostAddress(final InetAddress localHost) {
        if (localHost instanceof Inet6Address) {
            return "[" + localHost.getHostAddress() + "]";
        }
        return localHost.getHostAddress();
    }

    /**
     * Parses a {@code host:port} string into a resolved socket address. IPv6 hosts may be
     * bracketed ({@code [::1]:8080}).
     *
     * @throws IllegalArgumentException if the string carries no port, or the port is not a
     *                                  number within 0-65535
     */
    public static SocketAddress toSocketAddress(final String addr) {
        HostAndPort hostAndPort = parseHostAndPort(addr);
        if (!hostAndPort.hasPort()) {
            throw new IllegalArgumentException("address without a port: " + addr);
        }
        return new InetSocketAddress(hostAndPort.getHost(), hostAndPort.getPort());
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

    /**
     * Parses a dotted IPv4 string into its 32-bit representation (a signed int, so
     * {@code 255.255.255.255} comes back as {@code -1}).
     *
     * @throws IllegalArgumentException when the string is not a valid IPv4 literal
     */
    public static int ipToInt(String ip) {
        InetAddress address = parseIp(ip);
        if (!(address instanceof Inet4Address)) {
            throw new IllegalArgumentException("not an IPv4 literal: " + ip);
        }
        return ipToInt(address);
    }

    /**
     * Whether an IPv4 address falls inside the given CIDR block; {@code /0} matches every
     * address.
     *
     * @throws IllegalArgumentException when the ip is not a valid IPv4 literal, the cidr has no
     *                                  {@code /prefix} part, or the prefix is outside 0-32
     */
    public static boolean ipInCIDR(String ip, String cidr) {
        String[] network = cidr.split("/");
        if (network.length != 2) {
            throw new IllegalArgumentException("cidr without a /prefix: " + cidr);
        }

        int prefixLength;
        try {
            prefixLength = Integer.parseInt(network[1]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("cidr prefix is not a number: " + cidr, e);
        }
        if (prefixLength < 0 || prefixLength > 32) {
            throw new IllegalArgumentException("cidr prefix out of range 0-32: " + cidr);
        }

        return NetUtil.isInRange(ip, cidr);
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
            throw new IllegalArgumentException("illegal ipv4 bytes, length: " + ip.length);
        }

        InetAddress address;
        try {
            // a 4-byte array is always a valid address, the catch is unreachable by construction
            address = InetAddress.getByAddress(ip);
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("illegal ipv4 bytes, length: " + ip.length, e);
        }
        return address.isSiteLocalAddress() || address.isLoopbackAddress();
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

    // ---------- guava thin wrappers: InetAddresses ----------

    /** whether the string is a valid IPv4 or IPv6 literal, no DNS */
    public static boolean isValidIp(String text) {
        return InetAddresses.isInetAddress(text);
    }

    /**
     * Parses an IPv4 or IPv6 literal without attempting a DNS lookup.
     *
     * @throws IllegalArgumentException when the string is not a valid IP literal
     */
    public static InetAddress parseIp(String text) {
        return InetAddresses.forString(text);
    }

    /**
     * Formats an address as a canonical literal: IPv6 runs of zeros are compressed to
     * {@code ::} per RFC 5952, no brackets and no zone identifier.
     */
    public static String ipToString(InetAddress address) {
        return InetAddresses.toAddrString(address);
    }

    /**
     * The 32-bit big-endian form of an IPv4 address, or the last 32 bits of an IPv6 one
     * (so IPv4-mapped addresses still yield their embedded IPv4).
     */
    public static int ipToInt(InetAddress address) {
        return InetAddresses.coerceToInteger(address);
    }

    /** the inverse of {@link #ipToInt(InetAddress)}: the int is read as an unsigned IPv4 */
    public static Inet4Address intToIp(int ipv4) {
        return InetAddresses.fromInteger(ipv4);
    }

    /** the 128-bit unsigned value; IPv4 addresses are widened with 96 leading zero bits */
    public static BigInteger ipToBigInteger(InetAddress address) {
        return InetAddresses.toBigInteger(address);
    }

    // ---------- guava thin wrappers: HostAndPort ----------

    /**
     * Parses a {@code host:port} string: bracketed IPv6, bare IPv6 without a port, and plain
     * {@code host:port} all decode. Prefer this over {@link #getHostAndPort(String)} when the
     * input can be IPv6, because the hand-rolled split does not treat a bare IPv6 as a host.
     */
    public static HostAndPort parseHostAndPort(String address) {
        return HostAndPort.fromString(address);
    }

    /** formats host and port; an IPv6 host is bracketed, a plain host is passed through */
    public static String formatHostAndPort(String host, int port) {
        return HostAndPort.fromParts(host, port).toString();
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

    // ---------- bounded non-blocking handshake IO ----------
    // the handshake runs on a non-blocking channel and bounds itself with a Selector:
    // wait until ready or deadline. socket.setSoTimeout() is not honoured by a blocking
    // SocketChannel on every JDK, so a silent peer would hang such an exchange.

    /**
     * read exactly buffer.remaining() bytes before the deadline.
     *
     * @param channel    a non-blocking, connected channel. Its interest ops are left as they were:
     *                   closing this exchange's selector cancels its key, the channel's own
     *                   selector (registered elsewhere) is untouched
     * @param deadlineMs absolute deadline in epoch millis, comparable with System.currentTimeMillis()
     * @return false on EOF, error or deadline before the buffer was filled
     */
    public static boolean readFully(SocketChannel channel, ByteBuffer buffer, long deadlineMs) {
        try (Selector selector = openSelector()) {
            channel.register(selector, SelectionKey.OP_READ);
            while (buffer.hasRemaining()) {
                if (!waitForReady(selector, deadlineMs)) {
                    return false;
                }
                if (channel.read(buffer) < 0) {
                    return false; // EOF before the buffer was filled
                }
            }
            return true;
        } catch (IOException e) {
            log.debug("read failed, channel={}: {}", channel, e.toString());
            return false;
        }
    }

    /**
     * write the whole buffer before the deadline.
     *
     * @param channel    a non-blocking, connected channel. Its interest ops are left as they were
     * @param deadlineMs absolute deadline in epoch millis, comparable with System.currentTimeMillis()
     * @return false on error or deadline before the buffer was drained
     */
    public static boolean writeFully(SocketChannel channel, ByteBuffer buffer, long deadlineMs) {
        try (Selector selector = openSelector()) {
            channel.register(selector, SelectionKey.OP_WRITE);
            while (buffer.hasRemaining()) {
                if (!waitForReady(selector, deadlineMs)) {
                    return false;
                }
                // a non-blocking write takes back only what the socket buffer accepts and never
                // reports EOF: when the socket is full the next wait simply readies OP_WRITE again
                channel.write(buffer);
            }
            return true;
        } catch (IOException e) {
            log.debug("write failed, channel={}: {}", channel, e.toString());
            return false;
        }
    }

    /**
     * wait for a non-blocking connect to finish.
     *
     * @param channel    a non-blocking channel whose connect() returned false
     * @param deadlineMs absolute deadline in epoch millis, comparable with System.currentTimeMillis()
     * @return true when it is connected, false on refusal, error or deadline
     */
    public static boolean waitConnected(SocketChannel channel, long deadlineMs) {
        try (Selector selector = openSelector()) {
            channel.register(selector, SelectionKey.OP_CONNECT);
            return waitForReady(selector, deadlineMs) && channel.finishConnect();
        } catch (IOException e) {
            // finishConnect throws here on a refusal etc.
            log.debug("connect failed, channel={}: {}", channel, e.toString());
            return false;
        }
    }

    // ---------- hutool thin wrappers: NetUtil ----------

    /** true when a server socket can bind the port right now */
    public static boolean isUsableLocalPort(int port) {
        return NetUtil.isUsableLocalPort(port);
    }

    /**
     * a free port assigned by the kernel from the ephemeral range: the port is bound and
     * released atomically inside this call, no guessing and no probing. The kernel knows
     * every bind, including listeners bound to a single address that a wildcard probe
     * cannot see. The caller's next bind is what actually owns the port.
     */
    public static int getUsableLocalPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** a port number in the range 0-65535, the same bounds {@link #bytes2SocketAddress(byte[])} enforces */
    public static boolean isValidPort(int port) {
        return NetUtil.isValidPort(port);
    }

    /** the host name the local address reverse-maps to, {@code localhost} when it does not */
    public static String getLocalHostName() {
        return NetUtil.getLocalHostName();
    }

    /**
     * every IPv4 of this machine, loopback included, in interface-enumeration order;
     * hutool wraps a {@code SocketException} in its own {@code UtilException}.
     */
    public static Set<String> getLocalIpv4s() {
        return NetUtil.localIpv4s();
    }

    /** every IPv6 of this machine, loopback included, in interface-enumeration order */
    public static Set<String> getLocalIpv6s() {
        return NetUtil.localIpv6s();
    }

    /**
     * Resolves a host name to one IP, or the input when resolution fails. The silent fallback
     * is hutool's behavior, not a wolf convention: use {@link #getAllByName(String)} when an
     * unresolvable host must not look like a successful resolution.
     */
    public static String getIpByHost(String hostName) {
        return NetUtil.getIpByHost(hostName);
    }

    /** the unsigned 32-bit value of a dotted IPv4; the same number in an int goes negative above 127.x */
    public static long ipv4ToLong(String ipv4) {
        return NetUtil.ipv4ToLong(ipv4);
    }

    /** the inverse of {@link #ipv4ToLong(String)}; the low 32 bits of the argument are used */
    public static String longToIpv4(long ipv4) {
        return NetUtil.longToIpv4(ipv4);
    }

    /** the MAC of the interface holding the local address, {@code xx-xx-xx-xx-xx-xx}, or null when unavailable */
    public static String getLocalMacAddress() {
        return NetUtil.getLocalMacAddress();
    }

    /** the MAC of the interface holding the given address, {@code xx-xx-xx-xx-xx-xx}; null when unknown */
    public static String getMacAddress(InetAddress address) {
        return NetUtil.getMacAddress(address);
    }

    /**
     * whether a TCP connect to the endpoint succeeds within {@code timeoutMs}, the remote-side
     * counterpart of {@link #isUsableLocalPort(int)}. Any connect failure reports {@code false}.
     */
    public static boolean isOpen(InetSocketAddress address, int timeoutMs) {
        return NetUtil.isOpen(address, timeoutMs);
    }

    // ---------- JDK ----------

    /**
     * Every address a name resolves to, A and AAAA records in DNS order.
     *
     * @throws UnknownHostException when the host has no records
     */
    public static List<InetAddress> getAllByName(String host) throws UnknownHostException {
        return List.of(InetAddress.getAllByName(host));
    }

    /** @return the interface owning the address, or {@code null} when no interface reports it */
    public static NetworkInterface getInterfaceOf(InetAddress address) throws SocketException {
        return NetworkInterface.getByInetAddress(address);
    }

    /**
     * whether the host answered within {@code timeoutMs}: ICMP when the JVM has the privilege,
     * otherwise a TCP connect to port 7 (echo). A {@code false} result does not mean the host
     * is down, only that this specific probe did not answer.
     */
    public static boolean isReachable(String host, int timeoutMs) throws IOException {
        return InetAddress.getByName(host).isReachable(timeoutMs);
    }

    /** the FQDN the address reverse-maps to, falling back to the numeric literal when reverse DNS fails */
    public static String canonicalHostName(String host) throws UnknownHostException {
        return InetAddress.getByName(host).getCanonicalHostName();
    }

    // ---------- exclusive port probing ----------

    /**
     * fail when something already listens on the port. A plain bind without SO_REUSEADDR
     * is refused by a listening socket, and by sockets in TIME_WAIT too, so it is undone
     * right away and the real bind, with SO_REUSEADDR, gets past TIME_WAIT.
     *
     * <p>the probe and the real bind are not atomic: two servers started at the very same
     * instant can both pass it. What it does catch is a second server started by mistake
     * while the first one is already listening.
     *
     * @throws BindException if the port is already in use
     */
    public static void ensurePortFree(int port) throws IOException {
        // SO_REUSEADDR lets a restart get past TIME_WAIT sockets, but on some systems
        // (macOS, BSD) it also lets a second server listen on a port another one is
        // already listening on: two masters on one port, slaves land on either of them.
        // So the port is probed exclusively first
        try (ServerSocketChannel probe = ServerSocketChannel.open()) {
            probe.socket().bind(new InetSocketAddress(port));
        } catch (BindException e) {
            BindException inUse = new BindException("port " + port + " is already in use");
            inUse.initCause(e);
            throw inUse;
        }
    }

    // ---------- private helpers ----------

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
     * wait until the channel registered on the selector is ready for its interest ops. The
     * selector holds exactly this one key, so a positive select() means that channel got ready.
     *
     * @param deadlineMs absolute deadline in epoch millis, comparable with System.currentTimeMillis()
     * @return true when ready, false when the deadline passed first
     */
    private static boolean waitForReady(Selector selector, long deadlineMs) throws IOException {
        while (true) {
            long remainingMs = deadlineMs - System.currentTimeMillis();
            if (remainingMs <= 0) {
                return false;
            }
            if (selector.select(remainingMs) > 0) {
                selector.selectedKeys().clear();
                return true;
            }
            // a spurious wakeup selected nothing: loop on, the deadline above decides whether to wait again
        }
    }

}
