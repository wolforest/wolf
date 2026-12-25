package cn.coderule.common.util.io.file;

import cn.coderule.common.util.lang.text.StringUtil;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;

/**
 * com.wolf.framework.util.file
 *
 * @author Wingle
 * @since 2022/1/19 上午8:33
 **/
@Slf4j
public class DirUtil {
    public static final String MULTI_PATH_SEPARATOR = ",";

    public static Set<String> listFiles(String dir) {
        return listFiles(dir, 1);
    }

    public static Set<String> listFiles(String dir, int depth) {
        Set<String> result = new HashSet<>();
        if (StringUtil.isBlank(dir)) {
            return result;
        }

        try (Stream<Path> stream = Files.walk(Paths.get(dir), depth)) {
            return stream.filter(file -> !Files.isDirectory(file))
                    .map(Path::getFileName)
                    .map(Path::toString)
                    .collect(Collectors.toSet());
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage());
        }
    }

    public static void delete(Path path) {
        delete(path.toString());
    }

    public static void delete(String dir) {
        if (!FileUtil.exists(dir)) {
            return;
        }
        try {
            FileUtils.deleteDirectory(new File(dir));
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage());
        }
    }

    public static void createIfNotExists(String dir) {
        if (StringUtil.isBlank(dir)) {
            return;
        }

        if (!dir.contains(MULTI_PATH_SEPARATOR)) {
            File file = new File(dir);
            if (file.exists()) {
                return;
            }

            boolean result = file.mkdirs();
            if (!result) {
                log.error("create dir fail, dir:{}", dir);
            }
            return;
        }

        String[] dirs = dir.trim().split(MULTI_PATH_SEPARATOR);
        for (String aDir : dirs) {
            createIfNotExists(aDir);
        }
    }

    // ---------- commons-io thin wrappers: directory operations ----------
    public static void cleanDirectory(File directory) throws IOException {
        FileUtils.cleanDirectory(directory);
    }

    public static void copyDirectory(File srcDir, File destDir) throws IOException {
        FileUtils.copyDirectory(srcDir, destDir);
    }

    public static long sizeOfDirectory(File directory) {
        return FileUtils.sizeOfDirectory(directory);
    }

    public static void forceMkdirParent(File file) throws IOException {
        FileUtils.forceMkdirParent(file);
    }

    public static boolean isEmpty(File directory) throws IOException {
        return FileUtils.isEmptyDirectory(directory);
    }

    /**
     * Extensions are compared case-sensitively on every platform, with or without the leading
     * dot: "xml" and ".xml" both match "a.xml". {@code null} lists every file, an empty array
     * lists none. Directories are never listed.
     */
    public static Collection<File> listFilesByExtension(File directory, String[] extensions, boolean recursive) {
        return FileUtils.listFiles(directory, extensions, recursive);
    }

    /** the source directory ends up as a subdirectory of destDir */
    public static void copyDirectoryToDirectory(File sourceDir, File destDir) throws IOException {
        FileUtils.copyDirectoryToDirectory(sourceDir, destDir);
    }

    /** works for a file and for a directory, a directory ends up as a subdirectory of destination */
    public static void copyToDirectory(File source, File destination) throws IOException {
        FileUtils.copyToDirectory(source, destination);
    }

}
