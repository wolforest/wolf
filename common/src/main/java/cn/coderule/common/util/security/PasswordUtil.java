package cn.coderule.common.util.security;

import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.util.lang.text.StringUtil;
import cn.hutool.crypto.digest.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import lombok.NonNull;

/**
 * Password hashing, verification and salt generation.
 *
 * <p>The legacy scheme is a salted sha512 truncated to 32 hex chars ({@link #encrypt}/{@link
 * #match}); the BCrypt ($2a$) methods are the upgrade path — verify old hashes with {@code
 * match} and migrate them rehash-on-login through {@link #encryptV2}/{@link #matchV2}.
 */
public class PasswordUtil {

    public static boolean validWeekPassword(String password) {
        return StringUtil.isNoneBlank(password)
            && password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[$@$!%*?&\\-_])[A-Za-z\\d$@$!%*?&\\-_]{8,20}");
    }

    // ---------- salt ----------
    /** 9 random bytes as unpadded url-base64: the historical default of 12 chars */
    public static String createSalt() {
        return createSalt(9);
    }

    /**
     * Random url-base64 salt of the requested byte length; 9 bytes is the floor, below it the
     * old implementation would have truncated a shorter encoding.
     */
    public static String createSalt(int length) {
        if (length < 9) {
            throw new IllegalArgumentException("salt length must be at least 9 bytes: " + length);
        }

        byte[] salt = new byte[length];

        SecureRandom random = new SecureRandom();
        random.nextBytes(salt);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(salt);
    }

    // ---------- legacy: salted sha512 truncated to 32 hex chars ----------
    public static boolean match(@NonNull String requestPassword, @NonNull String salt, @NonNull String password) {
        // String.equals returns at the first differing char, so its time tracks the matching
        // prefix; MessageDigest.isEqual always scans both arrays and folds the diff into an
        // accumulator, so the compare time does not depend on how much of the guess matched
        return MessageDigest.isEqual(
            password.getBytes(StandardCharsets.UTF_8),
            encrypt(requestPassword, salt).getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String encrypt(String userPassword, String salt) {
        if (null == userPassword || salt == null) {
            throw new IllegalArgumentException("password and salt can't be null");
        }

        String encryptedPassword = userPassword + salt;
        try {
            encryptedPassword = HashUtil.sha512(encryptedPassword).substring(0, 32);
        } catch (Exception e) {
            throw new SystemException("password encrypt failed");
        }

        return encryptedPassword;
    }

    // ---------- BCrypt ($2a$ format), the upgrade path for the truncated sha512 above ----------
    /**
     * Hashes with BCrypt and a random salt (cost 10), for new passwords. Existing hashes stay
     * verifiable through {@link #match}; migrate them rehash-on-login: verify with the old
     * algorithm first, then re-encrypt with this one.
     */
    public static String encryptV2(@NonNull String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /** the BCrypt cost factor, 4 to 31; every increment doubles the hashing time */
    public static String encryptV2(@NonNull String rawPassword, int logRounds) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt(logRounds));
    }

    /**
     * Verifies a raw password against a hash from {@link #encryptV2}. The comparison itself is
     * constant-time inside BCrypt; a malformed stored hash comes back as false.
     */
    public static boolean matchV2(@NonNull String rawPassword, @NonNull String hashed) {
        return BCrypt.checkpw(rawPassword, hashed);
    }
}
