package cn.coderule.common.util.io.compress;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.apache.commons.compress.archivers.tar.TarConstants.LF_LINK;
import static org.apache.commons.compress.archivers.tar.TarConstants.LF_SYMLINK;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.condition.OS.LINUX;
import static org.junit.jupiter.api.condition.OS.MAC;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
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
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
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

    // ---------- tar ----------
    @Test
    public void tarAndUntarADirectory(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        write(src.resolve("sub").resolve("b.txt"), "b");
        write(src.resolve("中文.txt"), "中文");
        Path tar = dir.resolve("src.tar");
        Path out = dir.resolve("out");

        File archive = CompressUtil.tar(tar.toFile(), src.toFile());
        File extracted = CompressUtil.untar(tar.toFile(), out.toFile());

        assertEquals(tar.toFile(), archive, "tar returns the archive");
        assertEquals(out.toFile(), extracted, "untar returns the output directory");
        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")), "each source sits at the root under its own name");
        assertEquals("b", Files.readString(out.resolve("src").resolve("sub").resolve("b.txt")));
        assertEquals("中文", Files.readString(out.resolve("src").resolve("中文.txt")), "entry names are UTF-8");
    }

    @Test
    public void tarGzWrapsATarInGzipAndUntarReadsBoth(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Path gz = dir.resolve("src.tar.gz");
        Path plain = dir.resolve("src.tar");

        CompressUtil.tarGz(gz.toFile(), src.toFile());
        CompressUtil.tar(plain.toFile(), src.toFile());

        assertEquals(0x1f, Files.readAllBytes(gz)[0] & 0xff, "gzip magic bytes");
        assertEquals(List.of("src/", "src/a.txt"), tarEntryNames(Files.readAllBytes(plain)));
        assertEquals(
            tarEntryNames(Files.readAllBytes(plain)),
            tarEntryNames(CompressUtil.gunzip(Files.readAllBytes(gz))),
            "the same entries, compressed or not"
        );

        CompressUtil.untar(gz.toFile(), dir.resolve("gz").toFile());
        CompressUtil.untar(plain.toFile(), dir.resolve("plain").toFile());
        assertEquals("a", Files.readString(dir.resolve("gz").resolve("src").resolve("a.txt")));
        assertEquals("a", Files.readString(dir.resolve("plain").resolve("src").resolve("a.txt")));
    }

    @Test
    public void untarReadsBzip2CompressedArchives(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Path bz2 = dir.resolve("src.tar.bz2");
        try (TarArchiveOutputStream out = new TarArchiveOutputStream(
            new BZip2CompressorOutputStream(Files.newOutputStream(bz2)))) {
            TarArchiveEntry entry = new TarArchiveEntry(src.resolve("a.txt").toFile(), "src/a.txt");
            out.putArchiveEntry(entry);
            try (InputStream in = Files.newInputStream(src.resolve("a.txt"))) {
                in.transferTo(out);
            }
            out.closeArchiveEntry();
        }
        Path out = dir.resolve("out");

        CompressUtil.untar(bz2.toFile(), out.toFile());

        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")));
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void theTarCommandReadsATarGz(@TempDir Path dir) throws Exception {
        assumeTarCommand();
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        write(src.resolve("sub").resolve("b.txt"), "b");
        Path gz = dir.resolve("src.tar.gz");
        Path out = dir.resolve("out");
        Files.createDirectories(out);
        CompressUtil.tarGz(gz.toFile(), src.toFile());

        runTar("-xzf", gz.toString(), "-C", out.toString());

        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("src").resolve("sub").resolve("b.txt")));
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void untarReadsWhatTheTarCommandWrites(@TempDir Path dir) throws Exception {
        assumeTarCommand();
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        write(src.resolve("sub").resolve("b.txt"), "b");
        write(src.resolve("中文.txt"), "中文");
        Path gz = dir.resolve("by-tar.tar.gz");
        Path out = dir.resolve("out");

        runTar("-czf", gz.toString(), "-C", src.getParent().toString(), src.getFileName().toString());
        CompressUtil.untar(gz.toFile(), out.toFile());

        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("src").resolve("sub").resolve("b.txt")));
        assertEquals("中文", Files.readString(out.resolve("src").resolve("中文.txt")));
    }

    @Test
    public void tarHandlesNamesOverOneHundredBytes(@TempDir Path dir) throws IOException {
        String longName = "l".repeat(120) + ".txt";
        Path src = dir.resolve("src");
        write(src.resolve(longName), "long");
        Path tar = dir.resolve("long.tar");
        Path out = dir.resolve("out");

        CompressUtil.tar(tar.toFile(), src.toFile());
        CompressUtil.untar(tar.toFile(), out.toFile());

        assertEquals("long", Files.readString(out.resolve("src").resolve(longName)));
    }

    @Test
    public void untarReadsAStreamAndClosesIt(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        write(src.resolve("sub").resolve("b.txt"), "b");
        Path tar = dir.resolve("src.tar");
        CompressUtil.tar(tar.toFile(), src.toFile());

        CloseTrackingInputStream in = new CloseTrackingInputStream(Files.readAllBytes(tar));
        Path out = dir.resolve("out");

        File extracted = CompressUtil.untar(in, out.toFile());

        assertEquals(out.toFile(), extracted);
        assertEquals("a", Files.readString(out.resolve("src").resolve("a.txt")));
        assertEquals("b", Files.readString(out.resolve("src").resolve("sub").resolve("b.txt")));
        assertTrue(in.closed, "the stream is closed once the archive is done");
    }

    @Test
    public void untarKeepsEntriesInsideTheOutputDirectory(@TempDir Path dir) throws IOException {
        // @TempDir is a fresh directory, so the parent is a shared place a slipping entry would land in
        Path evil = dir.getParent().resolve("wolf-tar-slip-" + System.nanoTime() + ".txt");
        Path tar = dir.resolve("slip.tar");
        try (TarArchiveOutputStream out = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
            out.putArchiveEntry(fileEntry("../" + evil.getFileName(), "evil"));
            out.write("evil".getBytes(UTF_8));
            out.closeArchiveEntry();
        }
        Path out = dir.resolve("out");

        assertThrows(IOException.class, () -> CompressUtil.untar(tar.toFile(), out.toFile()));

        assertFalse(Files.exists(evil), "no file is written outside the output directory");
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void untarRefusesToWriteThroughASymbolicLink(@TempDir Path dir) throws IOException {
        Path outside = Files.createDirectory(dir.resolve("outside"));
        Path out = Files.createDirectories(dir.resolve("out"));
        Files.createSymbolicLink(out.resolve("link"), outside);
        Path tar = dir.resolve("through.tar");
        try (TarArchiveOutputStream out2 = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
            out2.putArchiveEntry(fileEntry("link/evil.txt", "evil"));
            out2.write("evil".getBytes(UTF_8));
            out2.closeArchiveEntry();
        }

        assertThrows(IOException.class, () -> CompressUtil.untar(tar.toFile(), out.toFile()));

        assertFalse(Files.exists(outside.resolve("evil.txt")), "nothing lands on the other side of the link");
    }

    @Test
    public void untarRejectsLinkEntries(@TempDir Path dir) throws IOException {
        Path target = write(dir.resolve("target.txt"), "target");
        Path tar = dir.resolve("link.tar");
        try (TarArchiveOutputStream out = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
            out.putArchiveEntry(fileEntry("a.txt", "a"));
            out.write("a".getBytes(UTF_8));
            out.closeArchiveEntry();
            TarArchiveEntry symbolic = new TarArchiveEntry("sym.txt", LF_SYMLINK);
            symbolic.setLinkName(target.toString());
            out.putArchiveEntry(symbolic);
            out.closeArchiveEntry();
            TarArchiveEntry hard = new TarArchiveEntry("hard.txt", LF_LINK);
            hard.setLinkName(target.toString());
            out.putArchiveEntry(hard);
            out.closeArchiveEntry();
        }
        Path out = dir.resolve("out");

        IOException e = assertThrows(IOException.class, () -> CompressUtil.untar(tar.toFile(), out.toFile()));

        assertTrue(e.getMessage().contains("links"), e.getMessage());
        assertEquals("a", Files.readString(out.resolve("a.txt")), "the entries before it are in place");
        assertFalse(Files.exists(out.resolve("sym.txt")), "a symbolic link is not extracted as an empty file");
        assertFalse(Files.exists(out.resolve("hard.txt")), "a hard link is not extracted either");
    }

    @Test
    public void untarRejectsWhatIsNotATar(@TempDir Path dir) throws IOException {
        Path notes = write(dir.resolve("notes.txt"), "not an archive");
        Path zip = dir.resolve("a.zip");
        CompressUtil.zip(zip.toFile(), notes.toFile());
        Path out = dir.resolve("out");

        IOException e = assertThrows(IOException.class, () -> CompressUtil.untar(notes.toFile(), out.toFile()));
        assertTrue(e.getMessage().contains("not a tar archive"), e.getMessage());
        // a zip is an archive, but not a tar one
        assertThrows(IOException.class, () -> CompressUtil.untar(zip.toFile(), out.toFile()));
        assertFalse(Files.exists(out), "nothing is written for a rejected archive");
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void untarRestoresPermissionsAndModifiedTimes(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        Path script = write(src.resolve("run.sh"), "echo wolf");
        Path plain = write(src.resolve("plain.txt"), "plain");
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwx------"));
        Files.setPosixFilePermissions(plain, PosixFilePermissions.fromString("r--------"));
        FileTime modified = FileTime.from(Instant.parse("2020-01-02T03:04:05Z"));
        Files.setLastModifiedTime(script, modified);
        Files.setLastModifiedTime(plain, modified);
        Path tar = dir.resolve("src.tar");
        Path out = dir.resolve("out");

        CompressUtil.tar(tar.toFile(), src.toFile());
        CompressUtil.untar(tar.toFile(), out.toFile());

        assertEquals(
            PosixFilePermissions.fromString("rwx------"),
            Files.getPosixFilePermissions(out.resolve("src").resolve("run.sh")),
            "the executable bit survives"
        );
        assertEquals(PosixFilePermissions.fromString("r--------"), Files.getPosixFilePermissions(out.resolve("src").resolve("plain.txt")));
        assertEquals(modified, Files.getLastModifiedTime(out.resolve("src").resolve("run.sh")), "tar keeps whole seconds");
        assertEquals(modified, Files.getLastModifiedTime(out.resolve("src").resolve("plain.txt")));
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void untarWritesBelowAReadOnlyDirectory(@TempDir Path dir) throws IOException {
        Path tar = dir.resolve("locked.tar");
        try (TarArchiveOutputStream out = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
            TarArchiveEntry locked = new TarArchiveEntry("locked/");
            locked.setMode(040555);
            out.putArchiveEntry(locked);
            out.closeArchiveEntry();
            out.putArchiveEntry(fileEntry("locked/inside.txt", "inside"));
            out.write("inside".getBytes(UTF_8));
            out.closeArchiveEntry();
        }
        Path out = dir.resolve("out");
        Path locked = out.resolve("locked");

        try {
            CompressUtil.untar(tar.toFile(), out.toFile());

            assertEquals("inside", Files.readString(locked.resolve("inside.txt")));
            assertEquals(
                PosixFilePermissions.fromString("r-xr-xr-x"),
                Files.getPosixFilePermissions(locked),
                "the directory's own mode is applied once its children are written"
            );
        } finally {
            // otherwise the cleanup of the temporary directory cannot delete it
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void tarFollowsSymbolicLinksAndSkipsBrokenOnes(@TempDir Path dir) throws IOException {
        Path outside = write(dir.resolve("outside.txt"), "outside");
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Files.createSymbolicLink(src.resolve("link.txt"), outside);
        Files.createSymbolicLink(src.resolve("broken.txt"), dir.resolve("missing.txt"));
        Path tar = dir.resolve("src.tar");
        Path out = dir.resolve("out");

        CompressUtil.tar(tar.toFile(), src.toFile());
        CompressUtil.untar(tar.toFile(), out.toFile());

        Path link = out.resolve("src").resolve("link.txt");
        assertEquals("outside", Files.readString(link), "a link is stored as the file it points to");
        assertFalse(Files.isSymbolicLink(link));
        assertFalse(Files.exists(out.resolve("src").resolve("broken.txt")), "a broken link is skipped");
    }

    @Test
    @EnabledOnOs({LINUX, MAC})
    public void tarStopsAtASymbolicLinkCycle(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Files.createSymbolicLink(src.resolve("loop"), src);
        Path tar = dir.resolve("loop.tar");

        IOException e = assertThrows(IOException.class, () -> CompressUtil.tar(tar.toFile(), src.toFile()));

        assertTrue(e.getMessage().contains("cycle"), e.getMessage());
        assertFalse(Files.exists(tar), "the half-written archive is deleted");
    }

    @Test
    public void aFailedTarIsDeleted(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "a");
        Path tar = dir.resolve("failed.tar");

        assertThrows(
            IOException.class,
            () -> CompressUtil.tar(tar.toFile(), a.toFile(), dir.resolve("missing.txt").toFile())
        );

        assertFalse(Files.exists(tar), "a half-written archive never passes for a complete one");
    }

    @Test
    public void tarLeavesTheArchiveItselfOut(@TempDir Path dir) throws IOException {
        Path src = dir.resolve("src");
        write(src.resolve("a.txt"), "a");
        Path tar = src.resolve("backup.tar");

        CompressUtil.tar(tar.toFile(), src.toFile());

        assertEquals(List.of("src/", "src/a.txt"), tarEntryNames(Files.readAllBytes(tar)));
    }

    @Test
    public void tarArgumentsAreRejected(@TempDir Path dir) throws IOException {
        Path a = write(dir.resolve("a.txt"), "a");

        assertThrows(NullPointerException.class, () -> CompressUtil.tar(null, a.toFile()));
        assertThrows(NullPointerException.class, () -> CompressUtil.tarGz(dir.resolve("x.tar.gz").toFile(), (File[]) null));
        assertThrows(IllegalArgumentException.class, () -> CompressUtil.tar(dir.resolve("x.tar").toFile()));
        assertThrows(NullPointerException.class, () -> CompressUtil.untar((File) null, dir.toFile()));
        assertThrows(NullPointerException.class, () -> CompressUtil.untar(new ByteArrayInputStream(new byte[0]), null));
    }

    private static TarArchiveEntry fileEntry(String name, String content) {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setSize(content.getBytes(UTF_8).length);
        return entry;
    }

    private static List<String> tarEntryNames(byte[] tar) throws IOException {
        List<String> names = new ArrayList<>();
        try (TarArchiveInputStream in = new TarArchiveInputStream(new ByteArrayInputStream(tar))) {
            for (TarArchiveEntry entry; (entry = in.getNextEntry()) != null; ) {
                names.add(entry.getName());
            }
        }
        names.sort(null);
        return names;
    }

    private static void assumeTarCommand() {
        try {
            new ProcessBuilder("tar", "--version").redirectErrorStream(true).start().waitFor();
        } catch (IOException | InterruptedException e) {
            Assumptions.abort("no tar command on this machine");
        }
    }

    /** runs the system tar and fails the test with its output when it does not succeed */
    private static void runTar(String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add("tar");
        command.addAll(List.of(args));

        Process tar = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(tar.getInputStream().readAllBytes(), UTF_8);

        assertEquals(0, tar.waitFor(), "tar " + String.join(" ", args) + " failed: " + output);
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
