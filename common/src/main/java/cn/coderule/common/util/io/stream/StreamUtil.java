package cn.coderule.common.util.io.stream;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Objects;
import org.apache.commons.io.IOUtils;

/**
 * Stream reading, copying and comparing helpers.
 *
 * <p>None of the methods closes a stream it was given: the caller owns the streams and closes
 * them. A failure is reported as an {@link IOException}, never wrapped.
 */
public class StreamUtil {

    // ---------- commons-io thin wrappers: IOUtils ----------
    public static byte[] toByteArray(InputStream in) throws IOException {
        return IOUtils.toByteArray(in);
    }

    /** reads to the end of the stream, line breaks are kept */
    public static String toString(InputStream in, Charset charset) throws IOException {
        return IOUtils.toString(in, charset);
    }

    public static String toString(Reader reader) throws IOException {
        return IOUtils.toString(reader);
    }

    /** splits on LF, CRLF or CR and drops the line breaks */
    public static List<String> readLines(InputStream in, Charset charset) throws IOException {
        try {
            // IOUtils reports a failure as UncheckedIOException, the IOException inside is thrown instead
            return IOUtils.readLines(in, charset);
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    /** @return the number of bytes copied */
    public static long copy(InputStream in, OutputStream out) throws IOException {
        return IOUtils.copyLarge(in, out);
    }

    /** @return the number of characters copied */
    public static long copy(Reader reader, Writer writer) throws IOException {
        return IOUtils.copyLarge(reader, writer);
    }

    public static boolean contentEquals(InputStream a, InputStream b) throws IOException {
        return IOUtils.contentEquals(a, b);
    }

    /** the same stream when it is buffered already */
    public static BufferedInputStream buffer(InputStream in) {
        return IOUtils.buffer(in);
    }

    /** the same reader when it is buffered already */
    public static BufferedReader buffer(Reader reader) {
        return IOUtils.buffer(reader);
    }

    /** @throws EOFException when the stream ends before the buffer is full */
    public static void readFully(InputStream in, byte[] buffer) throws IOException {
        IOUtils.readFully(in, buffer);
    }

    // ---------- JDK ----------
    /**
     * Reads exactly {@code length} bytes.
     *
     * @throws EOFException when the stream ends before {@code length} bytes were read
     */
    public static byte[] readFully(InputStream in, int length) throws IOException {
        Objects.requireNonNull(in, "in");

        byte[] bytes = in.readNBytes(length);
        if (bytes.length < length) {
            throw new EOFException("end of stream after " + bytes.length + " of " + length + " bytes");
        }
        return bytes;
    }

    /** reads 4 bytes, most significant byte first */
    public static int readInt(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in");
        return new DataInputStream(in).readInt();
    }

    /** reads 8 bytes, most significant byte first */
    public static long readLong(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in");
        return new DataInputStream(in).readLong();
    }
}
