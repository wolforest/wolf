package cn.coderule.common.util.io.compress;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.util.ZipUtil;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.commons.compress.archivers.ArchiveException;
import org.apache.commons.compress.archivers.ArchiveStreamFactory;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarConstants;
import org.apache.commons.compress.compressors.CompressorException;
import org.apache.commons.compress.compressors.CompressorStreamFactory;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * gzip, zlib, zip and tar helpers.
 *
 * <p>The byte array methods convert data held in memory and throw the project's
 * {@link cn.coderule.common.lang.exception.lang.IOException}; the stream factories and the
 * archive methods declare {@code throws IOException}. Entry names in archives are written
 * and read as UTF-8.
 */
public class CompressUtil {

    // ---------- JDK java.util.zip: gzip ----------
    public static byte[] gzip(byte[] data) {
        Objects.requireNonNull(data, "data");

        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, data.length / 4));
        // the trailer is written when the stream is closed, so the bytes are taken after the block
        try (GZIPOutputStream gzipOut = new GZIPOutputStream(out)) {
            gzipOut.write(data);
        } catch (IOException e) {
            throw toIOException(e);
        }
        return out.toByteArray();
    }

    public static byte[] gunzip(byte[] data) {
        Objects.requireNonNull(data, "data");

        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw toIOException(e);
        }
    }

    public static GZIPOutputStream gzipOutputStream(OutputStream out) throws IOException {
        Objects.requireNonNull(out, "out");
        return new GZIPOutputStream(out);
    }

    public static GZIPInputStream gzipInputStream(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in");
        return new GZIPInputStream(in);
    }

    // ---------- JDK java.util.zip: zlib ----------
    /** zlib format with the default compression level */
    public static byte[] deflate(byte[] data) {
        return deflate(data, Deflater.DEFAULT_COMPRESSION);
    }

    /**
     * zlib format (RFC 1950): a header and an Adler-32 trailer around raw deflate, the layout
     * {@link DeflaterOutputStream} writes by default.
     *
     * @param level the compression level, 0 to 9 or one of the {@link Deflater} constants
     */
    public static byte[] deflate(byte[] data, int level) {
        Objects.requireNonNull(data, "data");

        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, data.length / 4));
        // the stream only ends a Deflater it created itself, so this one is ended here
        Deflater deflater = new Deflater(level);
        try (DeflaterOutputStream deflateOut = new DeflaterOutputStream(out, deflater)) {
            deflateOut.write(data);
        } catch (IOException e) {
            throw toIOException(e);
        } finally {
            deflater.end();
        }
        return out.toByteArray();
    }

    public static byte[] inflate(byte[] data) {
        Objects.requireNonNull(data, "data");

        try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(data))) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw toIOException(e);
        }
    }

    public static DeflaterOutputStream deflaterOutputStream(OutputStream out) {
        return deflaterOutputStream(out, Deflater.DEFAULT_COMPRESSION);
    }

    /** the returned stream ends its Deflater when closed */
    public static DeflaterOutputStream deflaterOutputStream(OutputStream out, int level) {
        Objects.requireNonNull(out, "out");

        // the stream only ends a Deflater it created itself, so this one is ended on close
        Deflater deflater = new Deflater(level);
        return new DeflaterOutputStream(out, deflater) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    deflater.end();
                }
            }
        };
    }

    public static InflaterInputStream inflaterInputStream(InputStream in) {
        Objects.requireNonNull(in, "in");
        return new InflaterInputStream(in);
    }

    // ---------- hutool thin wrappers: ZipUtil (zip archives) ----------
    /** withSrcDir is false: the entries sit at the root of the archive */
    public static File zip(String srcPath, String zipPath) throws IOException {
        return zip(srcPath, zipPath, false);
    }

    /**
     * @param withSrcDir true to keep the source directory itself as the root of its entries
     * @return the archive
     */
    public static File zip(String srcPath, String zipPath, boolean withSrcDir) throws IOException {
        try {
            return ZipUtil.zip(srcPath, zipPath, UTF_8, withSrcDir);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** each source file becomes an entry at the root of the archive, without its directory */
    public static File zip(File zipFile, File... srcFiles) throws IOException {
        try {
            return ZipUtil.zip(zipFile, UTF_8, false, srcFiles);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** writes the entries to the stream and closes it */
    public static void zip(OutputStream out, File... srcFiles) throws IOException {
        try {
            ZipUtil.zip(out, UTF_8, false, null, srcFiles);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** @return the output directory */
    public static File unzip(String zipPath, String outDir) throws IOException {
        try {
            return ZipUtil.unzip(zipPath, outDir, UTF_8);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** @return the output directory */
    public static File unzip(File zipFile, File outDir) throws IOException {
        try {
            return ZipUtil.unzip(zipFile, outDir, UTF_8);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** extracts the archive from a stream; UTF-8 entry names; the stream is closed once the archive is done */
    public static File unzip(InputStream in, File outDir) throws IOException {
        Objects.requireNonNull(in, "in");

        try {
            return ZipUtil.unzip(in, outDir, UTF_8);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** the bytes of a single entry; null when the archive holds no such entry */
    public static byte[] unzipFileBytes(String zipPath, String entryName) throws IOException {
        try {
            return ZipUtil.unzipFileBytes(zipPath, UTF_8, entryName);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    public static byte[] unzipFileBytes(File zipFile, String entryName) throws IOException {
        try {
            return ZipUtil.unzipFileBytes(zipFile, UTF_8, entryName);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    /** hands every entry to the consumer, which must consume the entry stream inside the callback */
    public static void read(ZipFile zipFile, Consumer<ZipEntry> consumer) throws IOException {
        Objects.requireNonNull(zipFile, "zipFile");

        try {
            ZipUtil.read(zipFile, consumer);
        } catch (IORuntimeException | UtilException e) {
            throw unwrap(e);
        }
    }

    // ---------- commons-compress thin wrappers: tar archives ----------
    /**
     * Writes a plain tar archive. Each source sits at the root of the archive under its own
     * name, a directory as a subtree. Symbolic links are followed, broken ones and special
     * files are skipped. An archive that fails halfway is deleted, so it never passes for a
     * complete one.
     *
     * @return the archive
     */
    public static File tar(File tarFile, File... srcFiles) throws IOException {
        return writeTar(tarFile, false, srcFiles);
    }

    /** the archive of {@link #tar(File, File...)} wrapped in gzip */
    public static File tarGz(File tarGzFile, File... srcFiles) throws IOException {
        return writeTar(tarGzFile, true, srcFiles);
    }

    /** @return the output directory */
    public static File untar(File tarFile, File outDir) throws IOException {
        Objects.requireNonNull(tarFile, "tarFile");

        try (InputStream in = new BufferedInputStream(Files.newInputStream(tarFile.toPath()))) {
            return untar(in, outDir);
        }
    }

    /**
     * Extracts the archive from a stream. The compression is read off the stream, so plain, gzip
     * and bzip2 archives work without further libraries; the stream is closed once the archive
     * is done.
     *
     * <p>An entry that would land outside the output directory, or a link or special file,
     * throws an {@link IOException} and stops the extraction. Modification times and
     * permissions are restored on file systems that keep them.
     *
     * @return the output directory
     */
    public static File untar(InputStream in, File outDir) throws IOException {
        Objects.requireNonNull(in, "in");
        Objects.requireNonNull(outDir, "outDir");

        try (InputStream source = in; TarArchiveInputStream tarIn = openTar(source)) {
            extract(tarIn, outDir.toPath());
        }
        return outDir;
    }

    private static File writeTar(File archive, boolean gzip, File... srcFiles) throws IOException {
        Objects.requireNonNull(archive, "archive");
        Objects.requireNonNull(srcFiles, "srcFiles");
        if (srcFiles.length == 0) {
            throw new IllegalArgumentException("srcFiles must not be empty");
        }
        Path archivePath = archive.toPath();
        if (archivePath.getParent() != null) {
            Files.createDirectories(archivePath.getParent());
        }

        try (OutputStream fileOut = Files.newOutputStream(archivePath);
             OutputStream out = gzip ? gzipOutputStream(fileOut) : fileOut;
             TarArchiveOutputStream tarOut = new TarArchiveOutputStream(out, UTF_8.name())) {
            // PAX records keep long names and big sizes readable everywhere
            tarOut.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
            tarOut.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);

            Set<Path> ancestors = new HashSet<>();
            for (File srcFile : srcFiles) {
                addTree(tarOut, srcFile, srcFile.getName(), ancestors, archive);
            }
        } catch (IOException | RuntimeException e) {
            // closing the stream completes the archive, so a failed one must go before it looks whole
            try {
                Files.deleteIfExists(archivePath);
            } catch (IOException failed) {
                e.addSuppressed(failed);
            }
            throw e;
        }
        return archive;
    }

    private static void addTree(TarArchiveOutputStream tarOut, File src, String name, Set<Path> ancestors,
        File archive) throws IOException {
        Path path = src.toPath();
        if (src.equals(archive) || (Files.isSymbolicLink(path) && !Files.exists(path))) {
            // the archive being written and a broken link hold nothing to archive
            return;
        }
        boolean directory = Files.isDirectory(path);
        if (!directory && !Files.isRegularFile(path)) {
            if (!Files.exists(path)) {
                throw new NoSuchFileException(path.toString());
            }
            // a socket, pipe or device holds nothing to archive
            return;
        }

        // a link to a directory is walked like the directory, so the walk has to notice a cycle
        Path real = directory ? path.toRealPath() : null;
        if (real != null && !ancestors.add(real)) {
            throw new IOException("symbolic link cycle at " + path);
        }

        TarArchiveEntry entry = new TarArchiveEntry(src, name);
        entry.setMode((entry.getMode() & ~0777) | permissionBits(path));
        tarOut.putArchiveEntry(entry);
        if (!directory) {
            try (InputStream in = Files.newInputStream(path)) {
                in.transferTo(tarOut);
            }
            tarOut.closeArchiveEntry();
            return;
        }
        tarOut.closeArchiveEntry();

        List<Path> children;
        try (Stream<Path> list = Files.list(path)) {
            children = list.sorted().toList();
        }
        for (Path child : children) {
            addTree(tarOut, child.toFile(), name + "/" + child.getFileName(), ancestors, archive);
        }
        ancestors.remove(real);
    }

    /** the rwxrwxrwx bits of the file, or the defaults when the file system keeps none */
    private static int permissionBits(Path path) throws IOException {
        int bits = Files.isDirectory(path) ? 0755 : 0644;
        if (path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            bits = 0;
            for (PosixFilePermission permission : Files.getPosixFilePermissions(path)) {
                bits |= 1 << (8 - permission.ordinal());
            }
        }
        return bits;
    }

    private static TarArchiveInputStream openTar(InputStream in) throws IOException {
        // the lookups below mark and reset the stream, so it has to buffer
        BufferedInputStream buffered = in instanceof BufferedInputStream already ? already : new BufferedInputStream(in);
        if (!isTar(buffered)) {
            buffered = new BufferedInputStream(decompress(buffered));
            if (!isTar(buffered)) {
                throw new IOException("not a tar archive");
            }
        }
        return new TarArchiveInputStream(buffered, UTF_8.name());
    }

    private static boolean isTar(InputStream in) throws IOException {
        try {
            return ArchiveStreamFactory.TAR.equals(ArchiveStreamFactory.detect(in));
        } catch (ArchiveException e) {
            return false;
        }
    }

    private static InputStream decompress(InputStream in) throws IOException {
        String compression;
        try {
            compression = CompressorStreamFactory.detect(in);
        } catch (CompressorException e) {
            throw new IOException("not a tar archive", e);
        }
        try {
            return new CompressorStreamFactory().createCompressorInputStream(compression, in);
        } catch (CompressorException e) {
            throw new IOException("cannot read the " + compression + " compressed tar", e);
        }
    }

    private record EntryState(Path path, int mode, FileTime modifiedTime) {
    }

    private static void extract(TarArchiveInputStream tarIn, Path outDir) throws IOException {
        Path root = outDir.toAbsolutePath().normalize();
        Files.createDirectories(root);
        Path realRoot = root.toRealPath();

        List<EntryState> files = new ArrayList<>();
        List<EntryState> directories = new ArrayList<>();
        for (TarArchiveEntry entry; (entry = tarIn.getNextEntry()) != null; ) {
            if (!tarIn.canReadEntryData(entry)) {
                throw new IOException("cannot read the tar entry " + entry.getName());
            }
            Path target = targetOf(root, realRoot, entry.getName());
            EntryState state = new EntryState(target, entry.getMode(), entry.getLastModifiedTime());
            // isFile() of commons-compress holds for anything but a directory, links included
            boolean regular = entry.getLinkFlag() == TarConstants.LF_NORMAL || entry.getLinkFlag() == TarConstants.LF_OLDNORM;
            if (entry.isDirectory()) {
                Files.createDirectories(target);
                directories.add(state);
            } else if (regular) {
                Files.createDirectories(target.getParent());
                Files.copy(tarIn, target, StandardCopyOption.REPLACE_EXISTING);
                files.add(state);
            } else {
                throw new IOException(
                    "cannot extract the tar entry " + entry.getName() + ": links and special files are not supported");
            }
        }

        // files first, then the deepest directory: a read-only directory must not block its own
        // children, and its time is set once nothing is written below it any more
        for (EntryState file : files) {
            restore(file);
        }
        directories.sort(Comparator.comparingInt((EntryState state) -> state.path().getNameCount()).reversed());
        for (EntryState directory : directories) {
            restore(directory);
        }
    }

    private static Path targetOf(Path root, Path realRoot, String name) throws IOException {
        Path target = root.resolve(name).normalize();
        // the real path catches a symbolic link already sitting inside the output directory
        if (!target.startsWith(root) || !target.toFile().getCanonicalFile().toPath().startsWith(realRoot)) {
            throw new IOException("the tar entry " + name + " escapes the output directory");
        }
        return target;
    }

    private static void restore(EntryState state) throws IOException {
        Path path = state.path();
        if (state.modifiedTime() != null) {
            Files.setLastModifiedTime(path, state.modifiedTime());
        }

        int bits = state.mode() & 0777;
        if (bits == 0 || !path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            return;
        }
        Set<PosixFilePermission> permissions = new HashSet<>();
        for (PosixFilePermission permission : PosixFilePermission.values()) {
            if ((bits & (1 << (8 - permission.ordinal()))) != 0) {
                permissions.add(permission);
            }
        }
        Files.setPosixFilePermissions(path, permissions);
    }

    private static cn.coderule.common.lang.exception.lang.IOException toIOException(IOException e) {
        return new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
    }

    /** hutool wraps IOException in unchecked exceptions, the original one goes back to the caller */
    private static IOException unwrap(RuntimeException e) {
        if (e.getCause() instanceof IOException io) {
            return io;
        }
        return new IOException(e.getMessage(), e);
    }
}
