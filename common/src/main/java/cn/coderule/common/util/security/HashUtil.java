package cn.coderule.common.util.security;

import com.google.common.hash.Hashing;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.NonNull;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.codec.digest.HmacUtils;

/**
 * com.wolf.common.util.encrypt
 *
 * @author Wingle
 * @since 2020/3/16 8:28 下午
 **/
public class HashUtil {
    @SuppressWarnings("ALL")
    public static String md5(@NonNull String str) {
        return Hashing.md5().hashUnencodedChars(str).toString();
    }

    @SuppressWarnings("ALL")
    public static String md5(byte[] bytes) {
        return Hashing.md5().hashBytes(bytes).toString();
    }

    // ---------- JDK MessageDigest: the raw digest, the md5 methods above return the hex ----------
    public static byte[] md5Bytes(byte[] data) {
        return newMessageDigest("MD5").digest(data);
    }

    public static int consistentHash(long input, int buckets) {
        return Hashing.consistentHash(input, buckets);
    }

    public static int crc32(byte[] bytes) {
        return Hashing.crc32().hashBytes(bytes).asInt();
    }

    public static int crc32(@NonNull String str) {
        return Hashing.crc32().hashBytes(str.getBytes(StandardCharsets.UTF_8)).asInt();
    }

    public static String murmur3(@NonNull String str) {
        return Hashing.murmur3_128().hashString(str, StandardCharsets.UTF_8).toString();
    }

    public static String murmur3_32(@NonNull String str) {
        return Hashing.murmur3_32_fixed().hashString(str, StandardCharsets.UTF_8).toString();
    }

    public static String sha512(@NonNull String str) {
        return Hashing.sha512().hashBytes(str.getBytes(StandardCharsets.UTF_8)).toString();
    }

    public static String sha512(byte[] bytes) {
        return Hashing.sha512().hashBytes(bytes).toString();
    }

    public static String sha256(@NonNull String str) {
        return Hashing.sha256().hashBytes(str.getBytes(StandardCharsets.UTF_8)).toString();
    }

    public static String sha256(byte[] bytes) {
        return Hashing.sha256().hashBytes(bytes).toString();
    }

    /** sha1 via the JDK: Guava's Hashing.sha1() is deprecated */
    public static String sha1(@NonNull String str) {
        return Hex.encodeHexString(newMessageDigest("SHA-1").digest(str.getBytes(StandardCharsets.UTF_8)));
    }

    public static String sha1(byte[] data) {
        return Hex.encodeHexString(newMessageDigest("SHA-1").digest(data));
    }

    // ---------- JDK MessageDigest: streaming digests, the caller's stream is not closed ----------
    public static String md5(InputStream in) throws IOException {
        return digestHex("MD5", in);
    }

    public static String md5(File file) throws IOException {
        return digestFile("MD5", file);
    }

    public static String sha1(InputStream in) throws IOException {
        return digestHex("SHA-1", in);
    }

    public static String sha1(File file) throws IOException {
        return digestFile("SHA-1", file);
    }

    public static String sha256(InputStream in) throws IOException {
        return digestHex("SHA-256", in);
    }

    public static String sha256(File file) throws IOException {
        return digestFile("SHA-256", file);
    }

    private static String digestHex(String algorithm, InputStream in) throws IOException {
        MessageDigest digest = newMessageDigest(algorithm);
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            digest.update(buffer, 0, read);
        }
        return Hex.encodeHexString(digest.digest());
    }

    private static String digestFile(String algorithm, File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return digestHex(algorithm, in);
        }
    }

    private static MessageDigest newMessageDigest(String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            // every JDK must provide MD5, SHA-1 and SHA-256
            throw new IllegalStateException(algorithm + " algorithm is not available", e);
        }
    }

    // ---------- commons-codec thin wrappers: HmacUtils ----------
    public static String hmacSha256Hex(byte[] key, byte[] data) {
        return HmacUtils.hmacSha256Hex(key, data);
    }

    public static String hmacSha256Hex(String key, String data) {
        return HmacUtils.hmacSha256Hex(key, data);
    }

    public static String hmacSha512Hex(byte[] key, byte[] data) {
        return HmacUtils.hmacSha512Hex(key, data);
    }

    public static String hmacSha512Hex(String key, String data) {
        return HmacUtils.hmacSha512Hex(key, data);
    }
}
