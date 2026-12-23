package cn.coderule.common.util.io.stream;

import java.io.Closeable;
import java.io.IOException;
import org.apache.commons.io.IOUtils;

/**
 * Closing helpers for the cases try-with-resources cannot cover, such as streams handed into a
 * method.
 */
public class CloseUtil {

    /** closes every one, an IOException raised by one of them is logged and swallowed */
    public static void closeQuietly(Closeable... closeables) {
        IOUtils.closeQuietly(closeables);
    }

    /** closes every one, even when an earlier one failed; all the failures travel in one exception */
    public static void close(Closeable... closeables) throws IOException {
        IOUtils.close(closeables);
    }
}
