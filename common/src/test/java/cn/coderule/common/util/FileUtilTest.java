package cn.coderule.common.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.util.io.FileUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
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

    public void test_resource_reader_work() {
        FileReader fileReader = FileUtil.getResourceFileReader("resource_read_test.txt");
        BufferedReader bufferedReader = new BufferedReader(fileReader);

        try {
            String line = bufferedReader.readLine();
            assertEquals("wolf", line, "FileUtil.getResourceFileReader fail");
        } catch (IOException e) {
            log.error("resource_read_test.txt doesn't exists");
        }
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
}
