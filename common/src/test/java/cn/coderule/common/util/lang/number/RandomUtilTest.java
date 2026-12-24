package cn.coderule.common.util.lang.number;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RandomUtilTest {

    @Test
    public void randomAlphabeticAndAscii() {
        String alphabetic = RandomUtil.randomAlphabetic(12);
        assertEquals(12, alphabetic.length());
        assertTrue(alphabetic.chars().allMatch(Character::isLetter), "alphabetic output: " + alphabetic);

        String ascii = RandomUtil.randomAscii(9);
        assertEquals(9, ascii.length());
        assertTrue(ascii.chars().allMatch(c -> c >= 32 && c <= 126), "ascii output: " + ascii);
    }

    @Test
    public void randomWithLengthRange() {
        for (int i = 0; i < 20; i++) {
            String s = RandomUtil.randomAlphanumeric(5, 10);
            assertTrue(s.length() >= 5 && s.length() < 10, "length out of [5,10): " + s);

            String digits = RandomUtil.randomNumeric(3, 6);
            assertTrue(digits.length() >= 3 && digits.length() < 6, "length out of [3,6): " + digits);
            assertTrue(digits.chars().allMatch(Character::isDigit), "numeric output: " + digits);
        }
    }

    @Test
    public void randomBytesReturnsTheRequestedLength() {
        assertEquals(16, RandomUtil.randomBytes(16).length);
        assertEquals(0, RandomUtil.randomBytes(0).length);

        // two draws should not be identical
        assertFalse(java.util.Arrays.equals(RandomUtil.randomBytes(16), RandomUtil.randomBytes(16)));
    }

    @Test
    public void randomBooleanProducesBothValues() {
        boolean sawTrue = false;
        boolean sawFalse = false;
        for (int i = 0; i < 100; i++) {
            if (RandomUtil.randomBoolean()) {
                sawTrue = true;
            } else {
                sawFalse = true;
            }
        }
        assertTrue(sawTrue && sawFalse, "both values occur over 100 draws");
    }
}
