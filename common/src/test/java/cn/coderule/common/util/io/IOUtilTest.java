package cn.coderule.common.util.io;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class IOUtilTest {

    // ---------- closing ----------

    @Test
    public void closeQuietlyClosesEveryOneAndSwallowsFailures() {
        CloseTracking a = new CloseTracking("a");
        CloseTracking b = new CloseTracking("b");
        b.failOnClose = true;

        IOUtil.closeQuietly(a, b, null);

        assertTrue(a.closed);
        assertTrue(b.closed, "a failing closeable does not stop the next one");
    }

    @Test
    public void closeQuietlyToleratesNothingToClose() {
        assertDoesNotThrow(() -> IOUtil.closeQuietly());
        assertDoesNotThrow(() -> IOUtil.closeQuietly((Closeable) null));
    }

    @Test
    public void closeClosesEveryOneAndCollectsTheFailures() {
        CloseTracking a = new CloseTracking("a");
        a.failOnClose = true;
        CloseTracking b = new CloseTracking("b");
        b.failOnClose = true;
        CloseTracking c = new CloseTracking("c");

        IOException e = assertThrows(IOException.class, () -> IOUtil.close(a, b, c));

        assertTrue(c.closed, "every closeable is closed even when earlier ones failed");
        assertTrue(e.getMessage().contains("boom a"), "every failure is reported: " + e.getMessage());
        assertTrue(e.getMessage().contains("boom b"), "every failure is reported: " + e.getMessage());
    }

    @Test
    public void closeIsQuietWhenNothingFails() {
        CloseTracking a = new CloseTracking("a");

        assertDoesNotThrow(() -> IOUtil.close(a, null));
        assertTrue(a.closed);
    }

    @Test
    public void closeQuietlySuppressFoldsCloseFailureIntoThrowable() {
        CloseTracking failing = new CloseTracking("a");
        failing.failOnClose = true;
        IOException original = new IOException("primary");

        IOException returned = IOUtil.closeQuietlySuppress(failing, original);

        assertSame(original, returned, "the throwable is handed back so it can be rethrown");
        assertEquals(1, returned.getSuppressed().length, "the close failure rides along as a suppressed exception");
        assertTrue(returned.getSuppressed()[0].getMessage().contains("boom a"));
    }

    @Test
    public void closeQuietlySuppressLeavesThrowableAloneWhenCloseSucceeds() {
        CloseTracking ok = new CloseTracking("a");
        IOException original = new IOException("primary");

        IOException returned = IOUtil.closeQuietlySuppress(ok, original);

        assertSame(original, returned);
        assertTrue(ok.closed);
        assertEquals(0, returned.getSuppressed().length);
    }

    @Test
    public void closeUrlConnectionIsSafeForNonHttpProtocols(@TempDir Path dir) throws IOException {
        URLConnection conn = dir.toUri().toURL().openConnection();

        assertDoesNotThrow(() -> IOUtil.close(conn));
    }

    // ---------- reading, writing, copying, comparing ----------

    @Test
    public void toByteArrayReadsTheWholeStream() throws IOException {
        byte[] data = new byte[100_000];
        new Random(3).nextBytes(data);

        try (InputStream in = new ByteArrayInputStream(data)) {
            assertArrayEquals(data, IOUtil.toByteArray(in));
        }
    }

    @Test
    public void toByteArrayWithLongSizeReadsExactly() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5})) {
            assertArrayEquals(new byte[]{1, 2, 3}, IOUtil.toByteArray(in, 3L));
            assertThrows(EOFException.class, () -> IOUtil.toByteArray(in, 4L), "the stream is short by one byte");
        }
    }

    @Test
    public void toByteArrayRejectsSizesThatDoNotFitAnInt() {
        assertThrows(IllegalArgumentException.class,
                () -> IOUtil.toByteArray(new ByteArrayInputStream(new byte[0]), (long) Integer.MAX_VALUE + 1),
                "an array cannot hold more than Integer.MAX_VALUE bytes");
        assertThrows(IllegalArgumentException.class,
                () -> IOUtil.toByteArray(new ByteArrayInputStream(new byte[0]), -1L));
    }

    @Test
    public void toStringKeepsLineBreaks() throws IOException {
        // the readLine loop this replaces would drop them
        try (InputStream in = new ByteArrayInputStream("a\r\nb\n".getBytes(UTF_8))) {
            assertEquals("a\r\nb\n", IOUtil.toString(in, UTF_8));
        }
        try (Reader reader = new StringReader("a\r\nb\n")) {
            assertEquals("a\r\nb\n", IOUtil.toString(reader));
        }
    }

    @Test
    public void toStringDecodesWithTheGivenCharset() throws IOException {
        Charset gbk = Charset.forName("GBK");
        try (InputStream in = new ByteArrayInputStream("价格".getBytes(gbk))) {
            assertEquals("价格", IOUtil.toString(in, gbk));
        }
    }

    @Test
    public void toInputStreamRoundTripsThroughToString() throws IOException {
        try (InputStream in = IOUtil.toInputStream("价格 wolf", UTF_8)) {
            assertEquals("价格 wolf", IOUtil.toString(in, UTF_8));
        }
    }

    @Test
    public void writeChunkedWritesTheWholeArray() throws IOException {
        byte[] data = new byte[20_000]; // longer than IOUtils.DEFAULT_BUFFER_SIZE, so the write really splits
        new Random(7).nextBytes(data);
        ByteArrayOutputStream sink = new ByteArrayOutputStream();

        IOUtil.writeChunked(data, sink);
        assertArrayEquals(data, sink.toByteArray(), "the chunks keep order and cover the whole array");

        char[] chars = "wolf wolf wolf wolf wolf".toCharArray();
        StringWriter writer = new StringWriter();
        IOUtil.writeChunked(chars, writer);
        assertEquals(new String(chars), writer.toString());
    }

    @Test
    public void writeChunkedIgnoresNullData() throws IOException {
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        StringWriter writer = new StringWriter();

        assertDoesNotThrow(() -> IOUtil.writeChunked((byte[]) null, sink));
        assertDoesNotThrow(() -> IOUtil.writeChunked((char[]) null, writer));

        assertEquals(0, sink.size());
        assertEquals("", writer.toString());
    }

    @Test
    public void readLinesSplitsOnEveryLineBreakStyle() throws IOException {
        try (InputStream in = new ByteArrayInputStream("a\nb\r\nc\r".getBytes(UTF_8))) {
            assertEquals(List.of("a", "b", "c"), IOUtil.readLines(in, UTF_8));
        }
    }

    @Test
    public void readLinesReportsFailureAsIOException() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("boom");
            }
        };

        IOException e = assertThrows(IOException.class, () -> IOUtil.readLines(failing, UTF_8));

        assertEquals("boom", e.getMessage(), "the UncheckedIOException of IOUtils is unwrapped");
    }

    @Test
    public void copyReturnsTheNumberOfBytesAndLeavesTheCallersStreamsOpen() throws IOException {
        byte[] data = new byte[10_000];
        new Random(5).nextBytes(data);
        TrackedInputStream in = new TrackedInputStream(data);
        TrackedOutputStream out = new TrackedOutputStream();

        long copied = IOUtil.copy(in, out);

        assertEquals(data.length, copied);
        assertArrayEquals(data, out.toByteArray());
        assertFalse(in.closed, "the input is left to the caller");
        assertFalse(out.closed, "the output is left to the caller");
    }

    @Test
    public void copyCountsCharacters() throws IOException {
        StringWriter out = new StringWriter();

        assertEquals(9L, IOUtil.copy(new StringReader("wolf wolf"), out));
        assertEquals("wolf wolf", out.toString());
    }

    @Test
    public void copyCountsBytesBeyondTheIntRange() throws IOException {
        long total = 3L * Integer.MAX_VALUE;

        assertEquals(total, IOUtil.copy(new ZeroInputStream(total), OutputStream.nullOutputStream()));
    }

    @Test
    public void copyFromUrlWritesToStreamAndFile(@TempDir Path dir) throws IOException {
        Path source = dir.resolve("source.bin");
        byte[] data = new byte[]{1, 2, 3, 4, 5, 6, 7, 8};
        Files.write(source, data);
        URL url = source.toUri().toURL();

        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        assertEquals(data.length, IOUtil.copy(url, sink));
        assertArrayEquals(data, sink.toByteArray());

        Path target = dir.resolve("target.bin");
        assertEquals(data.length, IOUtil.copy(url, target.toFile()));
        assertArrayEquals(data, Files.readAllBytes(target));
    }

    @Test
    public void contentEqualsComparesTheBytes() throws IOException {
        assertTrue(IOUtil.contentEquals(bytes("a"), bytes("a")));
        assertFalse(IOUtil.contentEquals(bytes("a"), bytes("b")));
        assertFalse(IOUtil.contentEquals(bytes("a"), bytes("ab")));

        assertTrue(IOUtil.contentEquals(null, null), "two absent streams are equal");
        assertFalse(IOUtil.contentEquals(null, bytes("")), "an absent stream differs from an empty one");
    }

    @Test
    public void bufferWrapsOnlyOnce() throws IOException {
        try (InputStream raw = new ByteArrayInputStream(new byte[8])) {
            BufferedInputStream buffered = IOUtil.buffer(raw);

            assertSame(buffered, IOUtil.buffer(buffered), "an already buffered stream is returned as is");
        }
        try (Reader raw = new StringReader("wolf")) {
            BufferedReader buffered = IOUtil.buffer(raw);

            assertSame(buffered, IOUtil.buffer(buffered), "an already buffered reader is returned as is");
            assertEquals("wolf", buffered.readLine());
        }
    }

    @Test
    public void readFullyIntoBufferFillsItOrFails() throws IOException {
        byte[] buffer = new byte[4];
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5})) {
            IOUtil.readFully(in, buffer);

            assertArrayEquals(new byte[]{1, 2, 3, 4}, buffer);
            assertEquals(5, in.read(), "the stream is positioned right after the buffer");
        }
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2})) {
            assertThrows(EOFException.class, () -> IOUtil.readFully(in, new byte[3]));
        }
    }

    @Test
    public void readFullyReadsExactlyTheRequestedLength() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5})) {
            assertArrayEquals(new byte[]{1, 2, 3}, IOUtil.readFully(in, 3));
            assertArrayEquals(new byte[]{4, 5}, IOUtil.readFully(in, 2));
        }
        try (InputStream in = new ByteArrayInputStream(new byte[0])) {
            assertEquals(0, IOUtil.readFully(in, 0).length, "zero bytes is not a failure");
        }
    }

    @Test
    public void readFullyReadsAcrossPartialReads() throws IOException {
        // a stream that hands out one byte per read call
        InputStream slow = new ByteArrayInputStream(new byte[]{1, 2, 3, 4}) {
            @Override
            public synchronized int read(byte[] b, int off, int len) {
                return super.read(b, off, Math.min(len, 1));
            }
        };

        assertArrayEquals(new byte[]{1, 2, 3, 4}, IOUtil.readFully(slow, 4));
    }

    @Test
    public void readFullyFailsWhenTheStreamEndsEarly() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3})) {
            EOFException e = assertThrows(EOFException.class, () -> IOUtil.readFully(in, 5));

            assertTrue(e.getMessage().contains("3 of 5"), "the message tells how much was read: " + e.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> IOUtil.readFully(new ByteArrayInputStream(new byte[1]), -1));
    }

    @Test
    public void readIntAndReadLongAreBigEndian() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})) {
            assertEquals(0x01020304, IOUtil.readInt(in));
            assertEquals(0x05060708090a0b0cL, IOUtil.readLong(in));
        }
    }

    @Test
    public void readIntAndReadLongFailWhenTheStreamEndsEarly() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3})) {
            assertThrows(EOFException.class, () -> IOUtil.readInt(in));
        }
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7})) {
            assertThrows(EOFException.class, () -> IOUtil.readLong(in));
        }
    }

    @Test
    public void nullStreamsAreRejected() {
        assertThrows(NullPointerException.class, () -> IOUtil.toByteArray(null));
        assertThrows(NullPointerException.class, () -> IOUtil.toString((InputStream) null, UTF_8));
        assertThrows(NullPointerException.class, () -> IOUtil.toString((Reader) null));
        assertThrows(NullPointerException.class, () -> IOUtil.readLines(null, UTF_8));
        assertThrows(NullPointerException.class, () -> IOUtil.copy((InputStream) null, OutputStream.nullOutputStream()));
        assertThrows(NullPointerException.class, () -> IOUtil.copy((Reader) null, new StringWriter()));
        assertThrows(NullPointerException.class, () -> IOUtil.buffer((InputStream) null));
        assertThrows(NullPointerException.class, () -> IOUtil.readFully((InputStream) null, 1));
        assertThrows(NullPointerException.class, () -> IOUtil.readInt(null));
        assertThrows(NullPointerException.class, () -> IOUtil.readLong(null));
    }

    private static InputStream bytes(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.US_ASCII));
    }

    private static class CloseTracking implements Closeable {
        private final String name;
        private boolean failOnClose;
        private boolean closed;

        CloseTracking(String name) {
            this.name = name;
        }

        @Override
        public void close() throws IOException {
            closed = true;
            if (failOnClose) {
                throw new IOException("boom " + name);
            }
        }
    }

    private static class TrackedInputStream extends ByteArrayInputStream {
        private boolean closed;

        TrackedInputStream(byte[] data) {
            super(data);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static class TrackedOutputStream extends ByteArrayOutputStream {
        private boolean closed;

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    /** as many zero bytes as asked for, without holding them in memory */
    private static class ZeroInputStream extends InputStream {
        private long remaining;

        ZeroInputStream(long size) {
            this.remaining = size;
        }

        @Override
        public int read() {
            byte[] one = new byte[1];
            return read(one, 0, 1) < 0 ? -1 : 0;
        }

        @Override
        public int read(byte[] b, int off, int len) {
            if (remaining <= 0) {
                return -1;
            }
            int count = (int) Math.min(len, remaining);
            Arrays.fill(b, off, off + count, (byte) 0);
            remaining -= count;
            return count;
        }
    }
}
