package cn.coderule.common.util.io.file;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import cn.coderule.common.lang.exception.SystemException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOCase;
import org.apache.commons.io.IOUtils;
import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.IORuntimeException;
import org.springframework.core.io.Resource;
import org.springframework.util.FileCopyUtils;
import cn.coderule.common.lang.exception.lang.FileNotFoundException;
import cn.coderule.common.util.lang.text.StringUtil;

import java.io.*;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.*;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * com.wolf.common.io.file
 *
 * @author Wingle
 * @since 2021/1/24 1:10 上午
 **/
@Slf4j
public class FileUtil {
    private static final String BAK_SUFFIX = ".bak";

    public static String fileToString(String path) {
        boolean pathExists = exists(path);
        boolean bakExists = exists(path + BAK_SUFFIX);

        if (!pathExists && !bakExists) {
            return null;
        }

        String realPath = pathExists ? path : path + BAK_SUFFIX;
        return readString(realPath);
    }

    /**
     * It's not thread safe
     * @param content content
     * @param path filePath
     */
    public static void stringToFile(String content, String path) {
        if (exists(path + BAK_SUFFIX)) {
            delete(path + BAK_SUFFIX);
        }

        if (exists(path)) {
            rename(path, path + BAK_SUFFIX);
        }

        writeString(content, path);
    }

    public static void writeString(String content, File file) {
        try (OutputStream os = Files.newOutputStream(Path.of(file.getAbsolutePath()))) {
            os.write(content.getBytes(UTF_8));
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
        }
    }

    public static void writeString(String content, String path) {
        try (OutputStream os = Files.newOutputStream(Path.of(path))) {
            os.write(content.getBytes(UTF_8));
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
        }
    }

    /**
     * Appends to the file, or overwrites it when append is false. Like the other write methods
     * here, the parent directory must exist; {@link #openOutputStream(File)} creates it.
     */
    public static void writeString(String content, File file, boolean append) {
        writeToFile(content.getBytes(UTF_8), file, append);
    }

    public static void writeBytes(byte[] data, String path) {
        writeBytes(data, new File(path));
    }

    public static void writeBytes(byte[] data, File file) {
        writeBytes(data, file, false);
    }

    /** Appends to the file, or overwrites it when append is false; the parent directory must exist */
    public static void writeBytes(byte[] data, File file, boolean append) {
        writeToFile(Objects.requireNonNull(data, "data"), file, append);
    }

    private static void writeToFile(byte[] data, File file, boolean append) {
        OpenOption[] options = append
            ? new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.APPEND}
            : new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING};
        try (OutputStream os = Files.newOutputStream(file.toPath(), options)) {
            os.write(data);
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
        }
    }

    public static String getExtension(String filename) {
        return getExtension(filename, false);
    }

    public static String getExtension(String filename, boolean withDot) {
        int idx = withDot ? 0 : 1;
        Optional<String> result = Optional.ofNullable(filename)
                .filter(f -> f.contains("."))
                .map(f -> f.substring(filename.lastIndexOf(".") + idx));

        return result.orElse("");
    }

    public static JSONObject readJSON(String path) {
        try (InputStream inputStream = Files.newInputStream(Path.of(path))) {
            return JSON.parseObject(inputStream, JSONObject.class, JSONReader.Feature.ErrorOnEnumNotMatch);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw new SystemException("read file failed : " + path, e);
        }
    }

    public static String readString(Resource resource) {
        try (Reader reader = new InputStreamReader(resource.getInputStream(), UTF_8)) {
            return FileCopyUtils.copyToString(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String readString(String path) {
        // explicit UTF-8: writeString writes UTF-8, the round trip must not depend on the platform charset
        try (Reader reader = new InputStreamReader(Files.newInputStream(Path.of(path)), UTF_8)) {
            return FileCopyUtils.copyToString(reader);
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
        }
    }

    public static byte[] readBytes(String path) {
        try {
            return Files.readAllBytes(Path.of(path));
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            throw new SystemException("fail to convert inputSteam to byte array : " + path, e);
        }
    }

    public static String readString(File file) {
        return readString(Objects.requireNonNull(file, "file").getAbsolutePath());
    }

    public static byte[] readBytes(File file) {
        return readBytes(Objects.requireNonNull(file, "file").getAbsolutePath());
    }

    public static boolean exists(String path) {
        if (StringUtil.isBlank(path)) {
            return false;
        }

        File file = new File(path);
        return file.exists();
    }

    public static String getFileName(String path) {
        if (StringUtil.isBlank(path)) {
            return "";
        }

        File file = new File(path);
        return file.getName();
    }

    public static void rename(String from, String to) {
        File fromFile = new File(from);
        File toFile = new File(to);

        if (!fromFile.exists() || toFile.exists()) {
            throw new cn.coderule.common.lang.exception.lang.IOException("Can't rename file: " + from + " to " + to);
        }

        boolean result = fromFile.renameTo(toFile);
        if (!result) {
            throw new cn.coderule.common.lang.exception.lang.IOException("Can't rename file: " + from + " to " + to);
        }
    }

    public static void delete(String path) {
        File file = new File(path);
        delete(file);
    }

    public static void delete(File file) {
        if (!file.exists()) {
            return;
        }

        boolean result = file.delete();
        if (!result) {
            throw new cn.coderule.common.lang.exception.lang.IOException("Can't delete file: " + file.getName());
        }
    }

    public static boolean deleteQuietly(String path) {
        File file = new File(path);
        return FileUtils.deleteQuietly(file);
    }

    public static boolean deleteQuietly(File file) {
        try {
            return file.delete();
        } catch (Exception var2) {
            return false;
        }
    }

    public static void closeChannel(FileChannel channel) {
        if (channel == null) {
            return;
        }

        try {
            channel.close();
        } catch (Exception e) {
            log.error("closeChannel exception", e);
        }
    }

    // ---------- commons-io thin wrappers: FileUtils ----------
    public static void moveFile(File src, File dest) throws IOException {
        FileUtils.moveFile(src, dest);
    }

    public static void moveToDirectory(File src, File destDir, boolean createDestDir) throws IOException {
        FileUtils.moveToDirectory(src, destDir, createDestDir);
    }

    public static void touch(File file) throws IOException {
        FileUtils.touch(file);
    }

    public static long sizeOf(File file) {
        return FileUtils.sizeOf(file);
    }

    public static long sizeOfDirectory(File directory) {
        return FileUtils.sizeOfDirectory(directory);
    }

    public static List<String> readLines(File file, Charset charset) throws IOException {
        return FileUtils.readLines(file, charset);
    }

    public static void writeLines(File file, Collection<?> lines, boolean append) throws IOException {
        FileUtils.writeLines(file, lines, append);
    }

    public static boolean isFileNewer(File file, long timeMillis) {
        return FileUtils.isFileNewer(file, timeMillis);
    }

    public static boolean isFileOlder(File file, long timeMillis) {
        return FileUtils.isFileOlder(file, timeMillis);
    }

    public static File createParentDirectories(File file) throws IOException {
        return FileUtils.createParentDirectories(file);
    }

    // ---------- commons-io thin wrappers: FilenameUtils ----------
    public static String getBaseName(String filename) {
        return FilenameUtils.getBaseName(filename);
    }

    public static String removeExtension(String filename) {
        return FilenameUtils.removeExtension(filename);
    }

    public static boolean isExtension(String filename, String... extensions) {
        return FilenameUtils.isExtension(filename, extensions);
    }

    public static String normalize(String filename) {
        return FilenameUtils.normalize(filename);
    }

    // ---------- commons-io thin wrappers: FilenameUtils (path & compare) ----------
    public static String getFullPath(String fileName) {
        return FilenameUtils.getFullPath(fileName);
    }

    public static String getFullPathNoEndSeparator(String fileName) {
        return FilenameUtils.getFullPathNoEndSeparator(fileName);
    }

    public static String getPath(String fileName) {
        return FilenameUtils.getPath(fileName);
    }

    public static String getPathNoEndSeparator(String fileName) {
        return FilenameUtils.getPathNoEndSeparator(fileName);
    }

    public static String getPrefix(String fileName) {
        return FilenameUtils.getPrefix(fileName);
    }

    public static String getName(String fileName) {
        return FilenameUtils.getName(fileName);
    }

    public static String separatorsToSystem(String path) {
        return FilenameUtils.separatorsToSystem(path);
    }

    public static String separatorsToUnix(String path) {
        return FilenameUtils.separatorsToUnix(path);
    }

    public static String separatorsToWindows(String path) {
        return FilenameUtils.separatorsToWindows(path);
    }

    public static boolean wildcardMatch(String fileName, String wildcardMatcher) {
        return FilenameUtils.wildcardMatch(fileName, wildcardMatcher);
    }

    public static boolean equals(String fileName1, String fileName2) {
        return FilenameUtils.equals(fileName1, fileName2);
    }

    public static boolean equalsNormalized(String fileName1, String fileName2) {
        return FilenameUtils.equalsNormalized(fileName1, fileName2);
    }

    public static boolean equalsNormalizedOnSystem(String fileName1, String fileName2) {
        return FilenameUtils.equalsNormalizedOnSystem(fileName1, fileName2);
    }

    /** null when either argument is null */
    public static String concat(String basePath, String fullFileNameToAdd) {
        return FilenameUtils.concat(basePath, fullFileNameToAdd);
    }

    public static int getPrefixLength(String fileName) {
        return FilenameUtils.getPrefixLength(fileName);
    }

    /** a drive root such as "c:/" is kept as is */
    public static String normalizeNoEndSeparator(String fileName) {
        return FilenameUtils.normalizeNoEndSeparator(fileName);
    }

    /** case-insensitive on Windows, where the file system ignores case */
    public static boolean equalsOnSystem(String fileName1, String fileName2) {
        return FilenameUtils.equalsOnSystem(fileName1, fileName2);
    }

    /** case-insensitive on Windows, where the file system ignores case */
    public static boolean wildcardMatchOnSystem(String fileName, String wildcardMatcher) {
        return FilenameUtils.wildcardMatch(fileName, wildcardMatcher, IOCase.SYSTEM);
    }

    // ---------- commons-io thin wrappers: IOUtils (classpath resources) ----------
    // commons-io's no-loader resource lookup resolves names relative to IOUtils' own package,
    // so pass an explicit (root-relative) classloader here
    private static ClassLoader resourceClassLoader() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return loader == null ? FileUtil.class.getClassLoader() : loader;
    }

    public static String readResourceString(String name) throws IOException {
        return IOUtils.resourceToString(name, UTF_8, resourceClassLoader());
    }

    public static byte[] readResourceBytes(String name) throws IOException {
        return IOUtils.resourceToByteArray(name, resourceClassLoader());
    }

    public static URL getResourceURL(String name) throws IOException {
        return IOUtils.resourceToURL(name, resourceClassLoader());
    }

    /** root-relative like the readers above; the caller closes the stream */
    public static InputStream getResourceStream(String name) {
        InputStream in = resourceClassLoader().getResourceAsStream(name);
        if (in == null) {
            throw new FileNotFoundException(name);
        }
        return in;
    }

    /**
     * Reads a classpath resource as characters, from the file system or from inside a jar.
     * UTF-8; the caller closes the reader.
     */
    public static Reader getResourceReader(String name) {
        return new InputStreamReader(getResourceStream(name), UTF_8);
    }

    // ---------- commons-io thin wrappers: FileUtils (file operations) ----------
    public static void forceDelete(File file) throws IOException {
        FileUtils.forceDelete(file);
    }

    public static void forceMkdir(File directory) throws IOException {
        FileUtils.forceMkdir(directory);
    }

    public static void copyFile(File srcFile, File destFile) throws IOException {
        FileUtils.copyFile(srcFile, destFile);
    }

    public static void copyFile(File srcFile, File destFile, boolean preserveFileDate) throws IOException {
        FileUtils.copyFile(srcFile, destFile, preserveFileDate);
    }

    public static void moveDirectory(File srcDir, File destDir) throws IOException {
        FileUtils.moveDirectory(srcDir, destDir);
    }

    public static boolean contentEquals(File file1, File file2) throws IOException {
        return FileUtils.contentEquals(file1, file2);
    }

    public static boolean directoryContains(File directory, File child) throws IOException {
        return FileUtils.directoryContains(directory, child);
    }

    public static boolean isSymlink(File file) throws IOException {
        return FileUtils.isSymlink(file);
    }

    public static boolean waitFor(File file, int seconds) {
        return FileUtils.waitFor(file, seconds);
    }

    public static long checksumCRC32(File file) throws IOException {
        return FileUtils.checksumCRC32(file);
    }

    public static String byteCountToDisplaySize(long size) {
        return FileUtils.byteCountToDisplaySize(size);
    }

    public static File getFile(String... names) {
        return FileUtils.getFile(names);
    }

    public static File getFile(File directory, String... names) {
        return FileUtils.getFile(directory, names);
    }

    public static File getTempDirectory() {
        return FileUtils.getTempDirectory();
    }

    public static String getTempDirectoryPath() {
        return FileUtils.getTempDirectoryPath();
    }

    public static File getUserDirectory() {
        return FileUtils.getUserDirectory();
    }

    public static String getUserDirectoryPath() {
        return FileUtils.getUserDirectoryPath();
    }

    public static void copyURLToFile(URL source, File destination) throws IOException {
        FileUtils.copyURLToFile(source, destination);
    }

    public static void copyURLToFile(URL source, File destination, int connectionTimeout, int readTimeout) throws IOException {
        FileUtils.copyURLToFile(source, destination, connectionTimeout, readTimeout);
    }

    public static void copyInputStreamToFile(InputStream source, File destination) throws IOException {
        FileUtils.copyInputStreamToFile(source, destination);
    }

    public static void copyFileToDirectory(File srcFile, File destDir) throws IOException {
        FileUtils.copyFileToDirectory(srcFile, destDir);
    }

    public static void moveFileToDirectory(File srcFile, File destDir, boolean createDestDir) throws IOException {
        FileUtils.moveFileToDirectory(srcFile, destDir, createDestDir);
    }

    /** the source directory ends up as a subdirectory of destDir */
    public static void moveDirectoryToDirectory(File source, File destDir, boolean createDestDir) throws IOException {
        FileUtils.moveDirectoryToDirectory(source, destDir, createDestDir);
    }

    public static boolean contentEqualsIgnoreEOL(File file1, File file2, String charsetName) throws IOException {
        return FileUtils.contentEqualsIgnoreEOL(file1, file2, charsetName);
    }

    public static FileInputStream openInputStream(File file) throws IOException {
        return FileUtils.openInputStream(file);
    }

    /** the parent directories are created when missing */
    public static FileOutputStream openOutputStream(File file) throws IOException {
        return FileUtils.openOutputStream(file);
    }

    /** the parent directories are created when missing */
    public static FileOutputStream openOutputStream(File file, boolean append) throws IOException {
        return FileUtils.openOutputStream(file, append);
    }

    // ---------- hutool thin wrappers: FileTypeUtil (magic numbers) ----------
    /**
     * The type from the magic number, e.g. "jpg", "pdf"; the stream variant comes back null when
     * unrecognized, the file variant falls back to the file's extension (an empty string when it
     * has none); the caller's stream is not closed.
     */
    public static String getType(InputStream in) throws IOException {
        try {
            return FileTypeUtil.getType(in);
        } catch (IORuntimeException e) {
            throw toIOException(e);
        }
    }

    public static String getType(File file) throws IOException {
        try {
            return FileTypeUtil.getType(file);
        } catch (IORuntimeException e) {
            throw toIOException(e);
        }
    }

    private static IOException toIOException(IORuntimeException e) {
        return e.getCause() instanceof IOException io
            ? io
            : new IOException(e.getMessage(), e);
    }
}
