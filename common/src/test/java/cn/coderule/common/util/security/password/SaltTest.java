package cn.coderule.common.util.security.password;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SaltTest {

    @Test
    public void createReturnsTheRequestedEntropy() {
        // the whole 32 random bytes encoded, not a 12-char truncation of them
        String salt = Salt.create(32);
        assertEquals(43, salt.length(), "32 bytes of url-base64 without padding");
        assertTrue(salt.matches("[A-Za-z0-9_-]{43}"));

        assertEquals(12, Salt.create(9).length(), "9 bytes encode to 12 chars");
        assertEquals(12, Salt.create().length(), "the default is 9 bytes");
    }

    @Test
    public void createRefusesALengthBelowNineBytes() {
        assertThrows(IllegalArgumentException.class, () -> Salt.create(8));
        assertThrows(IllegalArgumentException.class, () -> Salt.create(0));
    }
}
