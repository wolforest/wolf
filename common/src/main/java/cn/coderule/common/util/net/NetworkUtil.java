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
import java.nio.channels.Selector;
import java.nio.channels.spi.SelectorProvider;
import java.util.ArrayList;
import java.util.Enumeration;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NetworkUtil {

    public static String getLocalIP() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements(); ) {
                NetworkInterface item = e.nextElement();
                for (InterfaceAddress address : item.getInterfaceAddresses()) {
                    if (item.isLoopback() || !item.isUp()) {
                        continue;
                    }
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

    public static String getLocalAddress() {
        try {
            // Traversal Network interface to get the first non-loopBack and non-private address
            ArrayList<String> ipv4Result = new ArrayList<>();
            ArrayList<String> ipv6Result = new ArrayList<>();
            getAllAddresses(ipv4Result, ipv6Result);

            // prefer ipv4
            if (!ipv4Result.isEmpty()) {
                return selectIPV4(ipv4Result);
            }

            if (!ipv6Result.isEmpty()) {
                return ipv6Result.getFirst();
            }

            //If failed to find,fall back to localhost
            return getLocalHost();
        } catch (Exception e) {
            log.error("Failed to obtain local address", e);
        }

        return null;
    }

    public static String getLocalHost() throws UnknownHostException {
        final InetAddress localHost = InetAddress.getLocalHost();
        return normalizeHostAddress(localHost);
    }

    private static String selectIPV4(ArrayList<String> ipv4Result) {
        for (String ip : ipv4Result) {
            if (ip.startsWith("127.0")
                || ip.startsWith("192.168")
                || ip.startsWith("0.")) {
                continue;
            }

            return ip;
        }

        int lastIndex = ipv4Result.size() - 1;
        if (lastIndex == -1) {
            return null;
        }
        return ipv4Result.get(lastIndex);
    }

    private static void getAllAddresses(ArrayList<String> ipv4Result, ArrayList<String> ipv6Result) throws SocketException {
        Enumeration<NetworkInterface> enumeration = NetworkInterface.getNetworkInterfaces();
        while (enumeration.hasMoreElements()) {
            final NetworkInterface nif = enumeration.nextElement();
            if (isBridge(nif) || nif.isVirtual() || nif.isPointToPoint() || !nif.isUp()) {
                continue;
            }

            final Enumeration<InetAddress> en = nif.getInetAddresses();
            while (en.hasMoreElements()) {
                final InetAddress address = en.nextElement();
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
    }

    public static String normalizeHostAddress(final InetAddress localHost) {
        if (localHost instanceof Inet6Address) {
            return "[" + localHost.getHostAddress() + "]";
        } else {
            return localHost.getHostAddress();
        }
    }

    private static boolean isBridge(NetworkInterface networkInterface) {
        try {
            if (SystemUtil.isLinux()) {
                String interfaceName = networkInterface.getName();
                File file = new File("/sys/class/net/" + interfaceName + "/bridge");
                return file.exists();
            }
        } catch (SecurityException e) {
            //Ignore
        }
        return false;
    }

    public static SocketAddress toSocketAddress(final String addr) {
        int split = addr.lastIndexOf(":");
        if (split < 0) {
            throw new IllegalArgumentException("address without a port: " + addr);
        }

        String host = addr.substring(0, split);
        String port = addr.substring(split + 1);
        return new InetSocketAddress(host, Integer.parseInt(port));
    }

    public static String toString(final SocketAddress addr) {
        InetSocketAddress inetSocketAddress = (InetSocketAddress) addr;
        return inetSocketAddress.getAddress().getHostAddress() +
            ":" +
            inetSocketAddress.getPort();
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
        byte[] bytes = new byte[ip.length + 4];
        System.arraycopy(ip, 0, bytes, 0, ip.length);

        int port = inetSocketAddress.getPort();
        bytes[ip.length] = (byte) (port >>> 24);
        bytes[ip.length + 1] = (byte) (port >>> 16);
        bytes[ip.length + 2] = (byte) (port >>> 8);
        bytes[ip.length + 3] = (byte) port;
        return bytes;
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
        if (bytes.length != 8 && bytes.length != 20) {
            throw new IllegalArgumentException("illegal socket address bytes, length: " + bytes.length);
        }

        int ipLength = bytes.length == 8 ? 4 : 16;
        byte[] ip = new byte[ipLength];
        System.arraycopy(bytes, 0, ip, 0, ipLength);
        int port = ((bytes[ipLength] & 0xFF) << 24)
            | ((bytes[ipLength + 1] & 0xFF) << 16)
            | ((bytes[ipLength + 2] & 0xFF) << 8)
            | (bytes[ipLength + 3] & 0xFF);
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

    public static String toIpString(final String addr) {
        return toString(toSocketAddress(addr));
    }

    public static int ipToInt(String ip) {
        String[] ips = ip.split("\\.");
        return (Integer.parseInt(ips[0]) << 24)
            | (Integer.parseInt(ips[1]) << 16)
            | (Integer.parseInt(ips[2]) << 8)
            | Integer.parseInt(ips[3]);
    }

    public static boolean ipInCIDR(String ip, String cidr) {
        int ipAddr = ipToInt(ip);
        String[] cidrArr = cidr.split("/");
        int netId = Integer.parseInt(cidrArr[1]);
        int mask = 0xFFFFFFFF << (32 - netId);
        int cidrIpAddr = ipToInt(cidrArr[0]);

        return (ipAddr & mask) == (cidrIpAddr & mask);
    }

    public static String getAddress(SocketAddress socketAddress) {
        if (socketAddress == null) {
            return "";
        }

        // Default toString of InetSocketAddress is "hostName/IP:port"
        final String addr = socketAddress.toString();
        int index = addr.lastIndexOf("/");
        return (index != -1) ? addr.substring(index + 1) : addr;
    }

    public static Integer getPort(SocketAddress socketAddress) {
        if (socketAddress instanceof InetSocketAddress) {
            return ((InetSocketAddress) socketAddress).getPort();
        }
        return -1;
    }

    public static String replacePort(String address, int port) {
        String[] hostAndPort = getHostAndPort(address);
        return hostAndPort[0] + ":" + port;
    }

    public static String getHost(String address) {
        String[] hostAndPort = getHostAndPort(address);
        return hostAndPort[0];
    }

    public static String[] getHostAndPort(String address) {
        int split = address.lastIndexOf(":");
        return split < 0
            ? new String[]{address}
            : new String[]{address.substring(0, split), address.substring(split + 1)};
    }

    public static String getLocalAddr(final Channel channel) {
        SocketAddress remote = channel.localAddress();
        final String addr = remote != null ? remote.toString() : "";

        if (addr.isEmpty()) {
            return "";
        }

        int index = addr.lastIndexOf("/");
        if (index >= 0) {
            return addr.substring(index + 1);
        }

        return addr;
    }

    public static boolean isInternalIP(byte[] ip) {
        if (ip.length != 4) {
            throw new RuntimeException("illegal ipv4 bytes");
        }

        //10.0.0.0~10.255.255.255
        //172.16.0.0~172.31.255.255
        //192.168.0.0~192.168.255.255
        //127.0.0.0~127.255.255.255
        if (ip[0] == (byte) 10) {
            return true;
        } else if (ip[0] == (byte) 127) {
            return true;
        } else if (ip[0] == (byte) 172) {
            return ip[1] >= (byte) 16 && ip[1] <= (byte) 31;
        } else if (ip[0] == (byte) 192) {
            return ip[1] == (byte) 168;
        }
        return false;
    }

    public static String ipToIPv4Str(byte[] ip) {
        if (ip.length != 4) {
            return null;
        }
        return (ip[0] & 0xFF) +
            "." + (ip[1] & 0xFF) +
            "." + (ip[2] & 0xFF) +
            "." + (ip[3] & 0xFF);
    }

    public static String ipToIPv6Str(byte[] ip) {
        if (ip.length != 16) {
            return null;
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ip.length; i++) {
            String hex = Integer.toHexString(ip[i] & 0xFF);
            if (hex.length() < 2) {
                sb.append(0);
            }
            sb.append(hex);
            if (i % 2 == 1 && i < ip.length - 1) {
                sb.append(":");
            }
        }
        return sb.toString();
    }

    public static boolean isInternalV6IP(InetAddress inetAddr) {
        // Site local ipv6 address: fec0:xx:xx...
        return inetAddr.isAnyLocalAddress() // Wild card ipv6
            || inetAddr.isLinkLocalAddress() // Single broadcast ipv6 address: fe80:xx:xx...
            || inetAddr.isLoopbackAddress() //Loopback ipv6 address
            || inetAddr.isSiteLocalAddress();
    }



    public static Selector openSelector() throws IOException {
        Selector result = null;

        if (SystemUtil.isLinux()) {
            result = openLinuxSelector();
        }

        if (result == null) {
            result = Selector.open();
        }

        return result;
    }

    public static Selector openLinuxSelector() {
        try {
            final Class<?> providerClazz = Class.forName("sun.nio.ch.EPollSelectorProvider");
            try {
                final Method method = providerClazz.getMethod("provider");
                final SelectorProvider selectorProvider = (SelectorProvider) method.invoke(null);
                if (selectorProvider != null) {
                    return selectorProvider.openSelector();
                }
            } catch (final Exception e) {
                log.warn("Open epoll Selector for Linux platform exception", e);
            }
        } catch (final Exception e) {
            // ignore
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
