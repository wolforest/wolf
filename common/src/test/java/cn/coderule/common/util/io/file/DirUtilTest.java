package cn.coderule.common.util.io.file;

import cn.coderule.common.util.lang.text.StringUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class DirUtilTest {

    @Test
    public void createIfNotExists() {
        String tmpDir = System.getProperty("java.io.tmpdir");
        String path = tmpDir + StringUtil.uuid();

        DirUtil.createIfNotExists(path);
        assertTrue(FileUtil.exists(path), "createIfNotExists failed: ");

        FileUtil.delete(path);

    }

    @Test
    public void commonsWrappers() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("dirutil").toFile();
        java.io.File sub = new java.io.File(dir, "sub");
        DirUtil.createIfNotExists(sub.getAbsolutePath());
        assertTrue(sub.exists() && sub.isDirectory());

        java.io.File copy = new java.io.File(dir.getParentFile(), "copy");
        DirUtil.copyDirectory(dir, copy);
        assertTrue(copy.isDirectory());

        assertTrue(DirUtil.sizeOfDirectory(dir) >= 0);

        java.io.File f = new java.io.File(sub, "f.txt");
        FileUtil.writeString("x", f.getAbsolutePath());
        DirUtil.cleanDirectory(sub);
        assertTrue(sub.exists() && sub.listFiles().length == 0);
    }

    @Test
    public void isEmptyTellsAnEmptyDirectoryFromAFullOne(@TempDir Path dir) throws Exception {
        File empty = dir.resolve("empty").toFile();
        assertTrue(empty.mkdirs());
        File full = dir.resolve("full").toFile();
        assertTrue(full.mkdirs());
        assertTrue(new File(full, "f.txt").createNewFile());

        assertTrue(DirUtil.isEmpty(empty));
        assertFalse(DirUtil.isEmpty(full));
        assertThrows(IOException.class, () -> DirUtil.isEmpty(dir.resolve("missing").toFile()));
    }

    @Test
    public void listFilesByExtensionFiltersCaseSensitivelyAndRecursesOnDemand(@TempDir Path dir) throws Exception {
        // a case-insensitive file system keeps one entry for "b.xml" and "B.XML", so they live apart
        Files.createDirectories(dir.resolve("sub"));
        Files.createDirectories(dir.resolve("upper"));
        Files.writeString(dir.resolve("a.txt"), "a");
        Files.writeString(dir.resolve("b.xml"), "b");
        Files.writeString(dir.resolve("upper").resolve("B.XML"), "B");
        Files.writeString(dir.resolve("sub").resolve("c.xml"), "c");
        File tree = dir.toFile();

        assertEquals(Set.of("b.xml"), relativeNames(tree, DirUtil.listFilesByExtension(tree, new String[]{"xml"}, false)));
        assertEquals(Set.of("b.xml", "sub/c.xml"), relativeNames(tree, DirUtil.listFilesByExtension(tree, new String[]{"xml"}, true)));
        assertEquals(
            Set.of("b.xml", "sub/c.xml"),
            relativeNames(tree, DirUtil.listFilesByExtension(tree, new String[]{".xml"}, true)),
            "the leading dot is optional"
        );
        assertEquals(
            Set.of("upper/B.XML"),
            relativeNames(tree, DirUtil.listFilesByExtension(tree, new String[]{".XML"}, true)),
            "matched case-sensitively"
        );
        assertEquals(
            Set.of("a.txt", "b.xml", "upper/B.XML", "sub/c.xml"),
            relativeNames(tree, DirUtil.listFilesByExtension(tree, null, true)),
            "null lists every file and leaves directories out"
        );
        assertTrue(DirUtil.listFilesByExtension(tree, new String[0], true).isEmpty(), "an empty array lists nothing");
    }

    @Test
    public void copyDirectoryToDirectoryKeepsTheSourceDirectory(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("src").resolve("inner"));
        Files.writeString(dir.resolve("src").resolve("a.txt"), "a");
        Files.writeString(dir.resolve("src").resolve("inner").resolve("b.txt"), "b");
        File dest = dir.resolve("dest").toFile();

        DirUtil.copyDirectoryToDirectory(dir.resolve("src").toFile(), dest);

        assertEquals("a", Files.readString(dest.toPath().resolve("src").resolve("a.txt")));
        assertEquals("b", Files.readString(dest.toPath().resolve("src").resolve("inner").resolve("b.txt")));
    }

    @Test
    public void copyToDirectoryAcceptsFilesAndDirectories(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("srcdir"));
        Files.writeString(dir.resolve("srcdir").resolve("a.txt"), "a");
        Files.writeString(dir.resolve("loose.txt"), "loose");
        File dest = dir.resolve("dest").toFile();

        DirUtil.copyToDirectory(dir.resolve("loose.txt").toFile(), dest);
        DirUtil.copyToDirectory(dir.resolve("srcdir").toFile(), dest);

        assertEquals("loose", Files.readString(dest.toPath().resolve("loose.txt")));
        assertEquals("a", Files.readString(dest.toPath().resolve("srcdir").resolve("a.txt")));
    }

    private static Set<String> relativeNames(File root, Collection<File> files) {
        return files.stream()
            .map(file -> FileUtil.separatorsToUnix(root.toPath().relativize(file.toPath()).toString()))
            .collect(Collectors.toSet());
    }
}
