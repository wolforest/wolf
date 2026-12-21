package cn.coderule.common.util.security.password;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * com.wolf.common.util.encrypt
 *
 * @author Wingle
 * @since 2019/11/23 6:20 下午
 **/
public class Salt {
    public static String create() {
        return create(9);
    }

    public static String create(int length) {
        // 9 bytes is the historical default (12 url-base64 chars); below it the old
        // implementation would have truncated a shorter encoding
        if (length < 9) {
            throw new IllegalArgumentException("salt length must be at least 9 bytes: " + length);
        }

        byte[] salt = new byte[length];

        SecureRandom random = new SecureRandom();
        random.nextBytes(salt);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(salt);
    }
}
