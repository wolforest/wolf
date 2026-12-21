package cn.coderule.common.util.net;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
