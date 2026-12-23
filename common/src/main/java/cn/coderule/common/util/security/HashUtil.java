package cn.coderule.common.util.security;

import com.google.common.hash.Hashing;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.NonNull;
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
        try {
            return MessageDigest.getInstance("MD5").digest(data);
        } catch (NoSuchAlgorithmException e) {
            // the JDK must provide MD5 on every platform
            throw new IllegalStateException("MD5 algorithm is not available", e);
        }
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
