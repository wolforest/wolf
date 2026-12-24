package cn.coderule.common.util.security.password;

import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.util.security.HashUtil;
import cn.hutool.crypto.digest.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.Data;
import lombok.NonNull;

/**
 * com.wolf.common.util.encrypt
 *
 * @author Wingle
 * @since 2019/11/23 6:26 下午
 **/
@Data
public class Password {

    public static String createSalt() {
        return Salt.create();
    }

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
