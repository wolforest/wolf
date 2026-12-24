package cn.coderule.common.util.io.compress;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class CompressUtilTest {

    @Test
    public void gzipRoundTrips() {
        for (byte[] data : samples()) {
            assertArrayEquals(data, CompressUtil.gunzip(CompressUtil.gzip(data)));
        }
    }

    @Test
    public void gzipStartsWithTheMagicBytes() {
        byte[] gzip = CompressUtil.gzip("wolf".getBytes(UTF_8));

        assertEquals(0x1f, gzip[0] & 0xff);
        assertEquals(0x8b, gzip[1] & 0xff);
    }

    @Test
    public void gzipInteropsWithJdkStreams() throws IOException {
        byte[] data = samples().get(2);

        ByteArrayOutputStream jdkBytes = new ByteArrayOutputStream();
        try (GZIPOutputStream jdkOut = new GZIPOutputStream(jdkBytes)) {
            jdkOut.write(data);
        }
        assertArrayEquals(data, CompressUtil.gunzip(jdkBytes.toByteArray()), "bytes written by the JDK are read back");

        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(CompressUtil.gzip(data)))) {
            assertArrayEquals(data, in.readAllBytes(), "bytes written here are read by the JDK");
        }
    }

    @Test
    public void deflateRoundTrips() {
        for (byte[] data : samples()) {
            assertArrayEquals(data, CompressUtil.inflate(CompressUtil.deflate(data)));
        }
    }

    @Test
    public void deflateRoundTripsAtEveryLevel() {
        byte[] data = samples().get(2);

        for (int level = 0; level <= 9; level++) {
            assertArrayEquals(data, CompressUtil.inflate(CompressUtil.deflate(data, level)), "level " + level);
        }
        assertArrayEquals(
            data,
            CompressUtil.inflate(CompressUtil.deflate(data, Deflater.BEST_COMPRESSION)),
            "the Deflater constants are accepted"
        );
    }

    @Test
    public void deflateWritesZlibAndShrinksCompressibleData() {
        byte[] data = samples().get(2);

        byte[] zlib = CompressUtil.deflate(data);

        // CMF: deflate in a 32K window
        assertEquals(0x78, zlib[0] & 0xff);
        assertTrue(zlib.length < data.length / 10, "highly repetitive text compresses by more than 90%");
        // header (2) + deflate of nothing (2) + Adler-32 (4)
        assertEquals(8, CompressUtil.deflate(new byte[0]).length);
    }

    @Test
    public void deflateInteropsWithJdkStreams() throws IOException {
        byte[] data = samples().get(2);

        ByteArrayOutputStream jdkBytes = new ByteArrayOutputStream();
        try (DeflaterOutputStream jdkOut = new DeflaterOutputStream(jdkBytes)) {
            jdkOut.write(data);
        }
        assertArrayEquals(data, CompressUtil.inflate(jdkBytes.toByteArray()), "bytes written by the JDK are read back");

        try (InflaterInputStream in = new InflaterInputStream(
            new ByteArrayInputStream(CompressUtil.deflate(data, Deflater.BEST_COMPRESSION)))) {
            assertArrayEquals(data, in.readAllBytes(), "bytes written here are read by the JDK");
        }
    }

    @Test
    public void gzipStreamFactoriesRoundTrip() throws IOException {
        byte[] data = samples().get(2);

        ByteArrayOutputStream gzipBytes = new ByteArrayOutputStream();
        try (OutputStream gzipOut = CompressUtil.gzipOutputStream(gzipBytes)) {
            gzipOut.write(data);
        }
        assertArrayEquals(data, CompressUtil.gunzip(gzipBytes.toByteArray()));

        try (GZIPInputStream in = CompressUtil.gzipInputStream(new ByteArrayInputStream(gzipBytes.toByteArray()))) {
            assertArrayEquals(data, in.readAllBytes());
        }
    }

    @Test
    public void zlibStreamFactoriesRoundTrip() throws IOException {
        byte[] data = samples().get(2);

        for (int level = 0; level <= 9; level++) {
            ByteArrayOutputStream zlibBytes = new ByteArrayOutputStream();
            try (OutputStream deflateOut = CompressUtil.deflaterOutputStream(zlibBytes, level)) {
                deflateOut.write(data);
            }
            assertArrayEquals(data, CompressUtil.inflate(zlibBytes.toByteArray()), "level " + level);

            try (InflaterInputStream in = CompressUtil.inflaterInputStream(new ByteArrayInputStream(zlibBytes.toByteArray()))) {
                assertArrayEquals(data, in.readAllBytes(), "level " + level);
            }
        }

        ByteArrayOutputStream defaultBytes = new ByteArrayOutputStream();
        try (OutputStream deflateOut = CompressUtil.deflaterOutputStream(defaultBytes)) {
            deflateOut.write(data);
        }
        assertArrayEquals(data, CompressUtil.inflate(defaultBytes.toByteArray()), "the level defaults to the JDK default");
    }

    @Test
    public void gunzipRejectsTruncatedData() {
        byte[] gzip = CompressUtil.gzip("wolf".repeat(100).getBytes(UTF_8));
        byte[] truncated = Arrays.copyOf(gzip, gzip.length / 2);

        assertThrows(
            cn.coderule.common.lang.exception.lang.IOException.class,
            () -> CompressUtil.gunzip(truncated),
            "a stream cut before its trailer is reported, not returned as partial data"
        );
    }

    @Test
    public void inflateRejectsGarbage() {
        byte[] garbage = "not a zlib stream at all".getBytes(UTF_8);

        assertThrows(cn.coderule.common.lang.exception.lang.IOException.class, () -> CompressUtil.inflate(garbage));
    }

    @Test
    public void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> CompressUtil.gzip(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.gunzip(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.deflate(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.inflate(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.gzipOutputStream(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.gzipInputStream(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.deflaterOutputStream(null));
        assertThrows(NullPointerException.class, () -> CompressUtil.inflaterInputStream(null));
    }

    @Test
    public void zipAndUnzipADirectory(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        write(src.resolve("sub").resolve("b.txt"), "b");
        write(src.resolve("中文.txt"), "中文");
        Path zip = dir.resolve("src.zip");
        Path out = dir.resolve("out");

        File archive = CompressUtil.zip(src.toString(), zip.toString());
        File extracted = CompressUtil.unzip(zip.toString(), out.toString());

        assertEquals(zip.toFile(), archive, "zip returns the archive");
        assertEquals(out.toFile(), extracted, "unzip returns the output directory");
        assertEquals("a", Files.readString(out.resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("sub").resolve("b.txt")));
        assertEquals("中文", Files.readString(out.resolve("中文.txt")), "entry names are UTF-8");
    }

    @Test
    public void zipWithSrcDirKeepsTheSourceDirectoryAsRoot(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Path zip = dir.resolve("src.zip");
        Path out = dir.resolve("out");

        CompressUtil.zip(src.toString(), zip.toString(), true);
        CompressUtil.unzip(zip.toFile(), out.toFile());

        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")));
    }

    @Test
    public void zipFilesIntoAnArchive(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "a");
        Path b = write(dir.resolve("nested").resolve("b.txt"), "b");
        Path zip = dir.resolve("files.zip");
        Path out = dir.resolve("out");

        CompressUtil.zip(zip.toFile(), a.toFile(), b.toFile());
        CompressUtil.unzip(zip.toString(), out.toString());

        assertEquals("a", Files.readString(out.resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("b.txt")), "each file is an entry at the root of the archive");
    }

    @Test
    public void zipWritesEntriesToAnOutputStreamAndClosesIt(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "a");
        Path b = write(dir.resolve("b.txt"), "b");
        CloseTrackingOutputStream out = new CloseTrackingOutputStream();

        CompressUtil.zip(out, a.toFile(), b.toFile());

        assertTrue(out.closed, "the stream is closed once the archive is complete");
        assertEquals(List.of("a.txt", "b.txt"), entryNames(out.toByteArray()));
    }

    @Test
    public void unzipMissingArchiveThrowsTheOriginalIOException(@TempDir Path dir) {
        Path missing = dir.resolve("missing.zip");

        IOException e = assertThrows(
            IOException.class,
            () -> CompressUtil.unzip(missing.toString(), dir.resolve("out").toString())
        );

        assertTrue(e.getClass().getName().startsWith("java."), "the original JDK exception is thrown, got " + e.getClass());
    }

    @Test
    public void unzipKeepsEntriesInsideTheOutputDirectory(@TempDir Path dir) throws IOException {
        // @TempDir is a fresh directory, so the parent is a shared place a slipping entry would land in
        Path evil = dir.getParent().resolve("wolf-zip-slip-" + System.nanoTime() + ".txt");
        Path zip = dir.resolve("slip.zip");
        try (ZipOutputStream zipOut = new ZipOutputStream(Files.newOutputStream(zip), UTF_8)) {
            zipOut.putNextEntry(new ZipEntry("../" + evil.getFileName()));
            zipOut.write("evil".getBytes(UTF_8));
            zipOut.closeEntry();
        }
        Path out = dir.resolve("out");

        try {
            CompressUtil.unzip(zip.toString(), out.toString());
        } catch (IOException | RuntimeException e) {
            // rejected or skipped, either keeps the caller safe
        }

        assertFalse(Files.exists(evil), "no file is written outside the output directory");
    }

    @Test
    public void unzipReadsAStreamAndClosesIt(@TempDir Path dir) throws IOException {
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zipOut = new ZipOutputStream(zipBytes, UTF_8)) {
            zipOut.putNextEntry(new ZipEntry("a.txt"));
            zipOut.write("a".getBytes(UTF_8));
            zipOut.closeEntry();
            zipOut.putNextEntry(new ZipEntry("sub/b.txt"));
            zipOut.write("b".getBytes(UTF_8));
            zipOut.closeEntry();
        }

        CloseTrackingInputStream in = new CloseTrackingInputStream(zipBytes.toByteArray());
        Path out = dir.resolve("out");

        File extracted = CompressUtil.unzip(in, out.toFile());

        assertEquals(out.toFile(), extracted);
        assertEquals("a", Files.readString(out.resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("sub").resolve("b.txt")));
        assertTrue(in.closed, "the stream is closed once the archive is done");
    }

    @Test
    public void unzipFileBytesExtractsASingleEntry(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "payload");
        Path zip = dir.resolve("single.zip");

        CompressUtil.zip(zip.toFile(), a.toFile());

        assertArrayEquals("payload".getBytes(UTF_8), CompressUtil.unzipFileBytes(zip.toString(), "a.txt"));
        assertArrayEquals("payload".getBytes(UTF_8), CompressUtil.unzipFileBytes(zip.toFile(), "a.txt"));
    }

    @Test
    public void readHandsEveryEntryToTheConsumer(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "a");
        Path b = write(dir.resolve("b.txt"), "b");
        Path zip = dir.resolve("names.zip");

        CompressUtil.zip(zip.toFile(), a.toFile(), b.toFile());

        List<String> names = new ArrayList<>();
        try (ZipFile zipFile = new ZipFile(zip.toFile())) {
            CompressUtil.read(zipFile, entry -> names.add(entry.getName()));
        }

        assertTrue(names.contains("a.txt"));
        assertTrue(names.contains("b.txt"));
    }

    private static class CloseTrackingInputStream extends ByteArrayInputStream {
        private boolean closed;

        CloseTrackingInputStream(byte[] data) {
            super(data);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static List<byte[]> samples() {
        List<byte[]> samples = new ArrayList<>();
        samples.add(new byte[0]);
        samples.add(new byte[]{(byte) 0xff});
        samples.add("wolf compress ".repeat(5000).getBytes(UTF_8));
        byte[] noise = new byte[100_000];
        new Random(42).nextBytes(noise);
        samples.add(noise);
        return samples;
    }

    private static List<String> entryNames(byte[] zip) throws IOException {
        List<String> names = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip), UTF_8)) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                names.add(entry.getName());
            }
        }
        names.sort(null);
        return names;
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static class CloseTrackingOutputStream extends ByteArrayOutputStream {
        private boolean closed;

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
