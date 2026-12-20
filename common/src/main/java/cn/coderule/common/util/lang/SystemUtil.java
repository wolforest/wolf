package cn.coderule.common.util.lang;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.SystemUtils;

import java.io.File;
import java.nio.file.Path;

@Slf4j
public class SystemUtil {
    private static final int PROCESSOR_NUMBER = Runtime.getRuntime().availableProcessors();

    public static int getProcessorNumber() {
        return PROCESSOR_NUMBER;
    }

    public static long getPID() {
        return ProcessHandle.current().pid();
    }

    public static long getPageSize() {
        return 0;
    }

    public static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("windows");
    }

    public static boolean isLinux() {
        return System.getProperty("os.name").toLowerCase().contains("linux");
    }

    public static boolean isMac() {
        return System.getProperty("os.name").toLowerCase().contains("mac");
    }

    public static boolean isUnix() {
        return SystemUtils.IS_OS_UNIX;
    }

    // ---------- commons-lang3 thin wrappers: SystemUtils ----------
    public static String getHostName() {
        return SystemUtils.getHostName();
    }

    public static String getUserName() {
        return SystemUtils.getUserName();
    }

    public static File getUserHome() {
        return SystemUtils.getUserHome();
    }

    public static Path getUserHomePath() {
        return SystemUtils.getUserHomePath();
    }

    public static File getUserDir() {
        return SystemUtils.getUserDir();
    }

    public static Path getUserDirPath() {
        return SystemUtils.getUserDirPath();
    }

    public static File getJavaHome() {
        return SystemUtils.getJavaHome();
    }

    public static Path getJavaHomePath() {
        return SystemUtils.getJavaHomePath();
    }

    public static File getJavaIoTmpDir() {
        return SystemUtils.getJavaIoTmpDir();
    }

    public static Path getJavaIoTmpDirPath() {
        return SystemUtils.getJavaIoTmpDirPath();
    }
}
