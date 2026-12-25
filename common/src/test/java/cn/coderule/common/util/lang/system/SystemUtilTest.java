package cn.coderule.common.util.lang.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SystemUtilTest {

    @Test
    public void systemUtilsWrappers() {
        // IS_OS_UNIX semantics: false only on windows (macOS is unix)
        assertEquals(!SystemUtil.isWindows(), SystemUtil.isUnix());

        assertNotNull(SystemUtil.getUserName());
        assertEquals(System.getProperty("user.home"), SystemUtil.getUserHome().getAbsolutePath());
        assertEquals(System.getProperty("user.dir"), SystemUtil.getUserDirPath().toString());

        assertTrue(SystemUtil.getJavaHome().exists());
        assertTrue(SystemUtil.getJavaIoTmpDir().exists());

        String host = SystemUtil.getHostName();
        assertTrue(host == null || !host.isEmpty());
    }
}
