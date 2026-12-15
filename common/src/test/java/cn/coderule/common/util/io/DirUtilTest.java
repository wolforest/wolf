package cn.coderule.common.util.io;

import cn.coderule.common.util.lang.string.StringUtil;
import org.junit.jupiter.api.Test;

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
}
