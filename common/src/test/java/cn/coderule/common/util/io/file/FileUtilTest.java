package cn.coderule.common.util.io.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.util.io.stream.StreamUtil;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

@Slf4j
public class FileUtilTest {


    @Test


    public void testGetFileName() {
        String path = "/User/xxx/code/test.txt";
        assertEquals(FileUtil.getFileName(path), "test.txt", "File.getFileName Failed");
    }

    @Test

    public void testGetFileNameWithoutExtension() {
        String path = "/User/xxx/code/test";
        assertEquals(FileUtil.getFileName(path), "test", "File.getFileName Failed");
    }

    @Test
    public void getResourceReaderReadsClasspathContent() throws Exception {
        try (BufferedReader reader = new BufferedReader(FileUtil.getResourceReader("resource_read_test.txt"))) {
            assertEquals("wolf", reader.readLine(), "FileUtil.getResourceReader reads the resource");
        }
    }

    @Test
    public void getResourceReaderDecodesUtf8() throws Exception {
        try (Reader reader = FileUtil.getResourceReader("wolf-test-resource-utf8.txt")) {
            assertEquals("价格 wolf", StreamUtil.toString(reader), "the reader decodes UTF-8, not the platform charset");
        }
    }

    @Test
    public void missingResourcesAreRejectedByTheReader() {
        cn.coderule.common.lang.exception.lang.FileNotFoundException e = assertThrows(
            cn.coderule.common.lang.exception.lang.FileNotFoundException.class,
            () -> FileUtil.getResourceReader("no/such/resource.txt")
        );
        assertTrue(e.getMessage().contains("no/such/resource.txt"), e.getMessage());
    }

    @Test
    public void commonsWrappers() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("fileutil").toFile();
        java.io.File src = new java.io.File(dir, "a.txt");
        FileUtil.writeString("hello", src.getAbsolutePath());

        assertEquals("a", FileUtil.getBaseName("a.txt"));
        assertEquals("a", FileUtil.removeExtension("a.txt"));
        assertTrue(FileUtil.isExtension("a.txt", "txt"));
        assertEquals("a/b.txt", FileUtil.normalize("a/c/../b.txt"));
        assertTrue(FileUtil.sizeOf(src) >= 5);
        assertTrue(FileUtil.isFileNewer(src, 0));

        java.io.File dest = new java.io.File(dir, "b.txt");
        FileUtil.moveFile(src, dest);
        assertTrue(dest.exists() && !src.exists());
        assertEquals(1, FileUtil.readLines(dest, java.nio.charset.StandardCharsets.UTF_8).size());
    }

    @Test
    public void readBytesReturnsContent(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.bin");
        byte[] data = {1, 2, 3};
        Files.write(file, data);

        assertArrayEquals(data, FileUtil.readBytes(file.toString()));
    }

    @Test
    public void readBytesMissingFileThrowsSystemException(@TempDir Path dir) {
        String missing = dir.resolve("missing.bin").toString();

        SystemException e = assertThrows(SystemException.class, () -> FileUtil.readBytes(missing));
        assertTrue(e.getMessage().contains(missing));
    }

    @Test
    public void readResourceStringReadsClasspathContent() throws Exception {
        assertEquals("wolf", FileUtil.readResourceString("wolf-test-resource.txt"));
    }

    @Test
    public void readStringUsesUtf8AndTheWrapsCarryTheCause(@TempDir Path dir) throws Exception {
        // writeString writes UTF-8; readString must read UTF-8 back regardless of the platform charset
        Path file = dir.resolve("utf8.txt");
        String content = "价格 wolf";
        FileUtil.writeString(content, file.toString());
        assertEquals(content, FileUtil.readString(file.toString()));

        // a wrapped IOException keeps the original as its cause
        String unwritable = dir.resolve("no-such-dir").resolve("child").resolve("f.txt").toString();
        cn.coderule.common.lang.exception.lang.IOException e = assertThrows(
            cn.coderule.common.lang.exception.lang.IOException.class,
            () -> FileUtil.writeString("x", unwritable)
        );
        assertTrue(e.getCause() instanceof IOException, "the original IOException is the cause");
    }

    @Test
    public void readStringAndReadBytesAcceptFiles(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.txt");
        FileUtil.writeBytes("价格 wolf".getBytes(java.nio.charset.StandardCharsets.UTF_8), file.toString());

        assertEquals("价格 wolf", FileUtil.readString(file.toFile()));
        assertArrayEquals("价格 wolf".getBytes(java.nio.charset.StandardCharsets.UTF_8), FileUtil.readBytes(file.toFile()));
    }

    @Test
    public void readFileVariantsRejectNullAndReportMissingFilesLikeThePathVariants(@TempDir Path dir) {
        assertThrows(NullPointerException.class, () -> FileUtil.readString((File) null));
        assertThrows(NullPointerException.class, () -> FileUtil.readBytes((File) null));
        assertThrows(SystemException.class, () -> FileUtil.readBytes(dir.resolve("missing.bin").toFile()));
    }

    @Test
    public void writeBytesOverwritesThenAppends(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("bytes.bin");

        FileUtil.writeBytes(new byte[]{1, 2}, file.toString());
        assertArrayEquals(new byte[]{1, 2}, Files.readAllBytes(file));

        FileUtil.writeBytes(new byte[]{3}, file.toFile(), true);
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(file));

        FileUtil.writeBytes(new byte[]{9}, file.toFile(), false);
        assertArrayEquals(new byte[]{9}, Files.readAllBytes(file), "append false overwrites");
    }

    @Test
    public void writeStringAppendsWhenAsked(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lines.txt");

        FileUtil.writeString("a\n", file.toFile(), false);
        FileUtil.writeString("b\n", file.toFile(), true);

        assertEquals("a\nb\n", Files.readString(file));
    }

    @Test
    public void writeBytesWrapsTheCauseAndRejectsNullData(@TempDir Path dir) {
        Path unwritable = dir.resolve("no-such-dir").resolve("f.bin");

        cn.coderule.common.lang.exception.lang.IOException e = assertThrows(
            cn.coderule.common.lang.exception.lang.IOException.class,
            () -> FileUtil.writeBytes(new byte[]{1}, unwritable.toString())
        );
        assertTrue(e.getCause() instanceof IOException, "the original IOException is the cause");
        assertThrows(NullPointerException.class, () -> FileUtil.writeBytes(null, dir.resolve("x.bin").toFile()));
    }

    @Test
    public void openOutputStreamCreatesTheParentDirectories(@TempDir Path dir) throws Exception {
        File nested = dir.resolve("a").resolve("b").resolve("c.txt").toFile();

        try (FileOutputStream out = FileUtil.openOutputStream(nested)) {
            out.write('x');
        }
        assertEquals("x", Files.readString(nested.toPath()));

        try (FileOutputStream appending = FileUtil.openOutputStream(nested, true)) {
            appending.write('y');
        }
        assertEquals("xy", Files.readString(nested.toPath()));

        try (FileInputStream in = FileUtil.openInputStream(nested)) {
            assertEquals('x', in.read());
        }
    }

    @Test
    public void copyAndMoveIntoDirectories(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("a.txt");
        FileUtil.writeString("a", file.toString());

        File copyDest = dir.resolve("copy-dest").toFile();
        FileUtil.copyFileToDirectory(file.toFile(), copyDest);
        assertEquals("a", Files.readString(copyDest.toPath().resolve("a.txt")));
        assertTrue(Files.exists(file), "copying keeps the source");

        File moveDest = dir.resolve("move-dest").toFile();
        FileUtil.moveFileToDirectory(file.toFile(), moveDest, true);
        assertFalse(Files.exists(file), "moving drops the source");
        assertEquals("a", Files.readString(moveDest.toPath().resolve("a.txt")), "the destination directory is created on the way");

        Path tree = dir.resolve("tree");
        Files.createDirectories(tree);
        FileUtil.writeString("t", tree.resolve("t.txt").toString());
        FileUtil.moveDirectoryToDirectory(tree.toFile(), moveDest, true);
        assertEquals("t", Files.readString(moveDest.toPath().resolve("tree").resolve("t.txt")));
        assertFalse(Files.exists(tree));
    }

    @Test
    public void contentEqualsIgnoreEOL(@TempDir Path dir) throws Exception {
        Path lf = dir.resolve("lf.txt");
        Path crlf = dir.resolve("crlf.txt");
        Path other = dir.resolve("other.txt");
        Files.writeString(lf, "a\nb\n");
        Files.writeString(crlf, "a\r\nb\r\n");
        Files.writeString(other, "a\r\nb \r\n");

        assertTrue(FileUtil.contentEqualsIgnoreEOL(lf.toFile(), crlf.toFile(), "UTF-8"));
        assertFalse(FileUtil.contentEqualsIgnoreEOL(lf.toFile(), other.toFile(), "UTF-8"), "a trailing space is still a difference");
    }

    @Test
    public void concatJoinsAndNormalizes() {
        assertEquals("a/b.txt", FileUtil.separatorsToUnix(FileUtil.concat("a", "b.txt")));
        assertEquals("a/b.txt", FileUtil.separatorsToUnix(FileUtil.concat("a/", "b.txt")));
        assertEquals("a/b/d", FileUtil.separatorsToUnix(FileUtil.concat("a/b", "c/../d")));
        assertNull(FileUtil.concat(null, "b.txt"));
        assertNull(FileUtil.concat("a", null));
    }

    @Test
    public void prefixLengthAndNormalizeNoEndSeparator() {
        assertEquals(3, FileUtil.getPrefixLength("C:/a"), "a drive prefix");
        assertEquals(1, FileUtil.getPrefixLength("/a"), "an absolute path");
        assertEquals(0, FileUtil.getPrefixLength("a"), "a relative path");

        assertEquals("a/b", FileUtil.normalizeNoEndSeparator("a/b/"));
        assertEquals("a/b", FileUtil.normalizeNoEndSeparator("a/b"));
        assertEquals("c:/", FileUtil.normalizeNoEndSeparator("c:/"), "a drive root is kept");
    }

    @Test
    public void onSystemComparisonsFollowTheFileSystem() {
        boolean caseInsensitive = System.getProperty("os.name").toLowerCase().contains("win");

        assertEquals(caseInsensitive, FileUtil.equalsOnSystem("a", "A"), "case only matters on a case-sensitive file system");
        assertEquals(caseInsensitive, FileUtil.wildcardMatchOnSystem("README.MD", "*.md"));
        assertTrue(FileUtil.wildcardMatchOnSystem("README.MD", "README.MD"));
        assertFalse(FileUtil.wildcardMatchOnSystem("README", "*.md"));
    }

    @Test
    public void getResourceStreamAndUrlReadClasspathContent() throws Exception {
        try (InputStream in = FileUtil.getResourceStream("wolf-test-resource.txt")) {
            assertEquals("wolf", new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }

        assertNotNull(FileUtil.getResourceURL("wolf-test-resource.txt"));
    }

    @Test
    public void missingResourcesAreReported() {
        cn.coderule.common.lang.exception.lang.FileNotFoundException notFound = assertThrows(
            cn.coderule.common.lang.exception.lang.FileNotFoundException.class,
            () -> FileUtil.getResourceStream("no/such/resource.txt")
        );
        assertTrue(notFound.getMessage().contains("no/such/resource.txt"), notFound.getMessage());

        IOException io = assertThrows(IOException.class, () -> FileUtil.getResourceURL("no/such/resource.txt"));
        assertTrue(io.getMessage().contains("no/such/resource.txt"), io.getMessage());
    }

    @Test
    public void readJSONParsesAFile(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.writeString(file, "{\"name\":\"wolf\",\"tags\":[\"a\",\"b\"]}");

        JSONObject json = FileUtil.readJSON(file.toString());

        assertEquals("wolf", json.getString("name"));
        assertEquals(2, json.getJSONArray("tags").size());
    }

    @Test
    public void readJSONReportsMissingFilesAsSystemException(@TempDir Path dir) {
        String missing = dir.resolve("missing.json").toString();

        SystemException e = assertThrows(SystemException.class, () -> FileUtil.readJSON(missing));
        assertTrue(e.getMessage().contains(missing), e.getMessage());
    }

    @Test
    public void getTypeRecognizesTheMagicNumber(@TempDir Path dir) throws Exception {
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        Path file = dir.resolve("pic.jpg");
        Files.write(file, jpeg);

        assertEquals("jpg", FileUtil.getType(file.toFile()));

        boolean[] closed = {false};
        InputStream in = new ByteArrayInputStream(jpeg) {
            @Override
            public void close() {
                closed[0] = true;
            }
        };
        assertEquals("jpg", FileUtil.getType(in));
        assertFalse(closed[0], "the caller's stream is not closed");
    }

    @Test
    public void unknownTypesFallBackToTheExtensionAndComeBackNullWithoutOne(@TempDir Path dir) throws Exception {
        byte[] unknownBytes = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
        Path withExtension = dir.resolve("blob.bin");
        Path withoutExtension = dir.resolve("blob");
        Files.write(withExtension, unknownBytes);
        Files.write(withoutExtension, unknownBytes);

        assertEquals("bin", FileUtil.getType(withExtension.toFile()), "the file variant falls back to the extension");
        assertEquals("", FileUtil.getType(withoutExtension.toFile()), "no extension and no magic number: an empty string");
    }
}
