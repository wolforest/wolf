package cn.coderule.common.util.io.compress;

import cn.hutool.core.exceptions.UtilException;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.util.ZipUtil;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * gzip, zlib and zip helpers.
 *
 * <p>The byte array methods convert data held in memory and throw the project's
 * {@link cn.coderule.common.lang.exception.lang.IOException}; the stream factories and the zip
 * archive methods declare {@code throws IOException}. Entry names in zip archives are written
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
