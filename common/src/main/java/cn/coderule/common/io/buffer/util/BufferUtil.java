package cn.coderule.common.io.buffer.util;

import cn.coderule.common.io.buffer.Buffer;
import java.net.SocketAddress;

public class BufferUtil {
    public static void writeSocketAddress(Buffer buffer, int index, SocketAddress address) {
        writeSocketAddress(buffer, index, address, SocketAddressType.AUTO);
    }

    public static void writeSocketAddress(Buffer buffer, int index, SocketAddress address, SocketAddressType type) {

    }

    public static void writeString(Buffer buffer, int index, String str) {
        writeString(buffer, index, str, LengthUnit.INT);
    }

    public static void writeString(Buffer buffer, int index, String str, LengthUnit unit) {

    }

    public static void writeBytes(Buffer buffer, int index, String str) {
        writeString(buffer, index, str, LengthUnit.INT);
    }

    public static void writeBytes(Buffer buffer, int index, String str, LengthUnit unit) {

    }

}
