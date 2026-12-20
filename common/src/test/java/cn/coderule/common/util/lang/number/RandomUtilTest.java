package cn.coderule.common.util.lang.number;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
