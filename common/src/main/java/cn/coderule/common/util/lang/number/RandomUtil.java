package cn.coderule.common.util.lang.number;

import java.util.concurrent.ThreadLocalRandom;
import org.apache.commons.lang3.RandomStringUtils;

/**
 * com.wolf.common.util.lang
 *
 * @author Wingle
 * @since 2020/7/13 9:15 上午
 **/
public class RandomUtil {
    public static String randomNumeric(int length) {
        return RandomStringUtils.randomNumeric(length);
    }

    public static long randomLong(long max) {
        return randomLong(0, max);
    }
    public static long randomLong(long min, long max) {
        return ThreadLocalRandom.current().nextLong(min, max);
    }

    public static int randomInt(int max) {
        return randomInt(0, max);
    }
    public static int randomInt(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max);
    }

    // ---------- commons-lang3 thin wrappers: RandomStringUtils ----------
    // note: commons-lang3 3.22+ deprecates these statics in favour of secure()/insecure() instances;
    // on 3.20.0 (current classpath) they are not deprecated
    public static String randomAlphabetic(int count) {
        return RandomStringUtils.randomAlphabetic(count);
    }

    public static String randomAlphabetic(int minLengthInclusive, int maxLengthExclusive) {
        return RandomStringUtils.randomAlphabetic(minLengthInclusive, maxLengthExclusive);
    }

    public static String randomAlphanumeric(int count) {
        return RandomStringUtils.randomAlphanumeric(count);
    }

    public static String randomAlphanumeric(int minLengthInclusive, int maxLengthExclusive) {
        return RandomStringUtils.randomAlphanumeric(minLengthInclusive, maxLengthExclusive);
    }

    public static String randomAscii(int count) {
        return RandomStringUtils.randomAscii(count);
    }

    public static String randomNumeric(int minLengthInclusive, int maxLengthExclusive) {
        return RandomStringUtils.randomNumeric(minLengthInclusive, maxLengthExclusive);
    }

    // ---------- hutool thin wrappers: cn.hutool.core.util.RandomUtil ----------
    public static byte[] randomBytes(int length) {
        return cn.hutool.core.util.RandomUtil.randomBytes(length);
    }

    public static boolean randomBoolean() {
        return cn.hutool.core.util.RandomUtil.randomBoolean();
    }
}
