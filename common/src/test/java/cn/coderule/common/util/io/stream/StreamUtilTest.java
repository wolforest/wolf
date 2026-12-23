package cn.coderule.common.util.io.stream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

public class StreamUtilTest {

    @Test
    public void toByteArrayReadsTheWholeStream() throws IOException {
        byte[] data = new byte[100_000];
        new Random(3).nextBytes(data);

        try (InputStream in = new ByteArrayInputStream(data)) {
            assertArrayEquals(data, StreamUtil.toByteArray(in));
        }
    }

    @Test
    public void toStringKeepsLineBreaks() throws IOException {
        // the readLine loop this replaces would drop them
        try (InputStream in = new ByteArrayInputStream("a\r\nb\n".getBytes(UTF_8))) {
            assertEquals("a\r\nb\n", StreamUtil.toString(in, UTF_8));
        }
        try (Reader reader = new StringReader("a\r\nb\n")) {
            assertEquals("a\r\nb\n", StreamUtil.toString(reader));
        }
    }

    @Test
    public void toStringDecodesWithTheGivenCharset() throws IOException {
        Charset gbk = Charset.forName("GBK");
        try (InputStream in = new ByteArrayInputStream("价格".getBytes(gbk))) {
            assertEquals("价格", StreamUtil.toString(in, gbk));
        }
    }

    @Test
    public void readLinesSplitsOnEveryLineBreakStyle() throws IOException {
        try (InputStream in = new ByteArrayInputStream("a\nb\r\nc\r".getBytes(UTF_8))) {
            assertEquals(List.of("a", "b", "c"), StreamUtil.readLines(in, UTF_8));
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

        IOException e = assertThrows(IOException.class, () -> StreamUtil.readLines(failing, UTF_8));

        assertEquals("boom", e.getMessage(), "the UncheckedIOException of IOUtils is unwrapped");
    }

    @Test
    public void copyReturnsTheNumberOfBytesAndLeavesTheCallersStreamsOpen() throws IOException {
        byte[] data = new byte[10_000];
        new Random(5).nextBytes(data);
        TrackedInputStream in = new TrackedInputStream(data);
        TrackedOutputStream out = new TrackedOutputStream();

        long copied = StreamUtil.copy(in, out);

        assertEquals(data.length, copied);
        assertArrayEquals(data, out.toByteArray());
        assertFalse(in.closed, "the input is left to the caller");
        assertFalse(out.closed, "the output is left to the caller");
    }

    @Test
    public void copyCountsCharacters() throws IOException {
        StringWriter out = new StringWriter();

        assertEquals(9L, StreamUtil.copy(new StringReader("wolf wolf"), out));
        assertEquals("wolf wolf", out.toString());
    }

    @Test
    public void copyCountsBytesBeyondTheIntRange() throws IOException {
        long total = 3L * Integer.MAX_VALUE;

        assertEquals(total, StreamUtil.copy(new ZeroInputStream(total), OutputStream.nullOutputStream()));
    }

    @Test
    public void contentEqualsComparesTheBytes() throws IOException {
        assertTrue(StreamUtil.contentEquals(bytes("a"), bytes("a")));
        assertFalse(StreamUtil.contentEquals(bytes("a"), bytes("b")));
        assertFalse(StreamUtil.contentEquals(bytes("a"), bytes("ab")));

        assertTrue(StreamUtil.contentEquals(null, null), "two absent streams are equal");
        assertFalse(StreamUtil.contentEquals(null, bytes("")), "an absent stream differs from an empty one");
    }

    @Test
    public void bufferWrapsOnlyOnce() throws IOException {
        try (InputStream raw = new ByteArrayInputStream(new byte[8])) {
            BufferedInputStream buffered = StreamUtil.buffer(raw);

            assertSame(buffered, StreamUtil.buffer(buffered), "an already buffered stream is returned as is");
        }
        try (Reader raw = new StringReader("wolf")) {
            BufferedReader buffered = StreamUtil.buffer(raw);

            assertSame(buffered, StreamUtil.buffer(buffered), "an already buffered reader is returned as is");
            assertEquals("wolf", buffered.readLine());
        }
    }

    @Test
    public void readFullyIntoBufferFillsItOrFails() throws IOException {
        byte[] buffer = new byte[4];
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5})) {
            StreamUtil.readFully(in, buffer);

            assertArrayEquals(new byte[]{1, 2, 3, 4}, buffer);
            assertEquals(5, in.read(), "the stream is positioned right after the buffer");
        }
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2})) {
            assertThrows(EOFException.class, () -> StreamUtil.readFully(in, new byte[3]));
        }
    }

    @Test
    public void readFullyReadsExactlyTheRequestedLength() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5})) {
            assertArrayEquals(new byte[]{1, 2, 3}, StreamUtil.readFully(in, 3));
            assertArrayEquals(new byte[]{4, 5}, StreamUtil.readFully(in, 2));
        }
        try (InputStream in = new ByteArrayInputStream(new byte[0])) {
            assertEquals(0, StreamUtil.readFully(in, 0).length, "zero bytes is not a failure");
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

        assertArrayEquals(new byte[]{1, 2, 3, 4}, StreamUtil.readFully(slow, 4));
    }

    @Test
    public void readFullyFailsWhenTheStreamEndsEarly() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3})) {
            EOFException e = assertThrows(EOFException.class, () -> StreamUtil.readFully(in, 5));

            assertTrue(e.getMessage().contains("3 of 5"), "the message tells how much was read: " + e.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> StreamUtil.readFully(new ByteArrayInputStream(new byte[1]), -1));
    }

    @Test
    public void readIntAndReadLongAreBigEndian() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})) {
            assertEquals(0x01020304, StreamUtil.readInt(in));
            assertEquals(0x05060708090a0b0cL, StreamUtil.readLong(in));
        }
    }

    @Test
    public void readIntAndReadLongFailWhenTheStreamEndsEarly() throws IOException {
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3})) {
            assertThrows(EOFException.class, () -> StreamUtil.readInt(in));
        }
        try (InputStream in = new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7})) {
            assertThrows(EOFException.class, () -> StreamUtil.readLong(in));
        }
    }

    @Test
    public void nullStreamsAreRejected() {
        assertThrows(NullPointerException.class, () -> StreamUtil.toByteArray(null));
        assertThrows(NullPointerException.class, () -> StreamUtil.toString((InputStream) null, UTF_8));
        assertThrows(NullPointerException.class, () -> StreamUtil.toString((Reader) null));
        assertThrows(NullPointerException.class, () -> StreamUtil.readLines(null, UTF_8));
        assertThrows(NullPointerException.class, () -> StreamUtil.copy((InputStream) null, OutputStream.nullOutputStream()));
        assertThrows(NullPointerException.class, () -> StreamUtil.copy((Reader) null, new StringWriter()));
        assertThrows(NullPointerException.class, () -> StreamUtil.buffer((InputStream) null));
        assertThrows(NullPointerException.class, () -> StreamUtil.readFully((InputStream) null, 1));
        assertThrows(NullPointerException.class, () -> StreamUtil.readInt(null));
        assertThrows(NullPointerException.class, () -> StreamUtil.readLong(null));
    }

    private static InputStream bytes(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.US_ASCII));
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
