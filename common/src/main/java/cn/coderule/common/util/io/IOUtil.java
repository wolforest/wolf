package cn.coderule.common.util.io;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Objects;
import org.apache.commons.io.IOUtils;

/**
 * Stream IO helpers: closing, reading, copying and comparing.
 *
 * <p>None of the read, copy and compare methods closes a stream it was given: the caller owns
 * the streams and closes them; a failure is reported as an {@link IOException}, never wrapped.
 * The {@code close} methods serve the cases try-with-resources cannot cover, such as streams
 * handed into a method.
 */
public class IOUtil {

    // ---------- commons-io thin wrappers: IOUtils, closing ----------

    /** closes every one, an IOException raised by one of them is swallowed */
    public static void closeQuietly(Closeable... closeables) {
        IOUtils.closeQuietly(closeables);
    }

    /** closes every one, even when an earlier one failed; all the failures travel in one exception */
    public static void close(Closeable... closeables) throws IOException {
        IOUtils.close(closeables);
    }

    /** closes one quietly, its failure rides along as a suppressed exception of {@code throwable} */
    public static <T extends Throwable> T closeQuietlySuppress(Closeable closeable, T throwable) {
        return IOUtils.closeQuietlySuppress(closeable, throwable);
    }

    /**
     * disconnects an {@link HttpURLConnection}, silently ignores every other connection type:
     * a plain {@link URLConnection} has no close semantics.
     */
    public static void close(URLConnection conn) {
        IOUtils.close(conn);
    }

    // ---------- commons-io thin wrappers: IOUtils ----------

    public static byte[] toByteArray(InputStream in) throws IOException {
        return IOUtils.toByteArray(in);
    }

    /**
     * Reads exactly {@code size} bytes into a new array, the long parameter suits a size taken
     * from {@link File#length()} or {@code Files.size(Path)}.
     *
     * @throws IllegalArgumentException when {@code size} is negative or larger than an int fits
     * @throws EOFException             when the stream ends before {@code size} bytes were read
     */
    public static byte[] toByteArray(InputStream in, long size) throws IOException {
        return IOUtils.toByteArray(in, size);
    }

    /** reads to the end of the stream, line breaks are kept */
    public static String toString(InputStream in, Charset charset) throws IOException {
        return IOUtils.toString(in, charset);
    }

    public static String toString(Reader reader) throws IOException {
        return IOUtils.toString(reader);
    }

    /** an in-memory stream over the encoded text, the counterpart of {@link #toString(InputStream, Charset)} */
    public static InputStream toInputStream(CharSequence text, Charset charset) {
        return IOUtils.toInputStream(text, charset);
    }

    /** writes the whole array, chunked at 8 KiB so a huge array does not reach the sink in one native copy */
    public static void writeChunked(byte[] data, OutputStream out) throws IOException {
        IOUtils.writeChunked(data, out);
    }

    /** the character counterpart of {@link #writeChunked(byte[], OutputStream)}, a null {@code data} is ignored */
    public static void writeChunked(char[] data, Writer writer) throws IOException {
        IOUtils.writeChunked(data, writer);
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

    /**
     * @return the number of bytes copied; the URL's own stream is opened and closed here,
     *         the given output is left to the caller
     */
    public static long copy(URL url, OutputStream out) throws IOException {
        return IOUtils.copy(url, out);
    }

    /**
     * @return the number of bytes written; the file is created or replaced, and closed here
     *         whatever the outcome
     */
    public static long copy(URL url, File file) throws IOException {
        return IOUtils.copy(url, file);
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
