package cn.coderule.common.util.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class PasswordUtilTest {

    @Test
    public void matchComparesTheEncryptedPassword() {
        String salt = PasswordUtil.createSalt();
        String encrypted = PasswordUtil.encrypt("secret", salt);

        assertTrue(PasswordUtil.match("secret", salt, encrypted));
        assertFalse(PasswordUtil.match("wrong", salt, encrypted));
        assertFalse(PasswordUtil.match("secret", "other-salt", encrypted));
    }

    @Test
    public void encryptProducesA32CharHexDigest() {
        String encrypted = PasswordUtil.encrypt("secret", PasswordUtil.createSalt());
        assertEquals(32, encrypted.length(), "truncated sha512 hex");
        assertTrue(encrypted.matches("[0-9a-f]{32}"));
    }

    @Test
    public void bcryptRoundTrip() {
        String hashed = PasswordUtil.encryptV2("secret");

        assertTrue(hashed.startsWith("$2a$10$"), "default cost 10: " + hashed);
        assertTrue(PasswordUtil.matchV2("secret", hashed));
        assertFalse(PasswordUtil.matchV2("wrong", hashed));
        assertFalse(PasswordUtil.matchV2("secret", "not-a-hash"), "a malformed hash is false, not an exception");
    }

    @Test
    public void bcryptCostIsConfigurable() {
        String hashed = PasswordUtil.encryptV2("secret", 12);

        assertTrue(hashed.startsWith("$2a$12$"), "the requested cost lands in the hash: " + hashed);
        assertTrue(PasswordUtil.matchV2("secret", hashed));
    }

    @Test
    public void oldAndNewHashesAreDifferentWorlds() {
        String salt = PasswordUtil.createSalt();

        // the legacy digest is a 32-char hex, the BCrypt one a $2a$ string; they never verify each other
        String legacy = PasswordUtil.encrypt("secret", salt);
        assertFalse(PasswordUtil.matchV2("secret", legacy));
    }

    @Test
    public void createSaltReturnsTheRequestedEntropy() {
        // the whole 32 random bytes encoded, not a 12-char truncation of them
        String salt = PasswordUtil.createSalt(32);
        assertEquals(43, salt.length(), "32 bytes of url-base64 without padding");
        assertTrue(salt.matches("[A-Za-z0-9_-]{43}"));

        assertEquals(12, PasswordUtil.createSalt(9).length(), "9 bytes encode to 12 chars");
        assertEquals(12, PasswordUtil.createSalt().length(), "the default is 9 bytes");
    }

    @Test
    public void createSaltRefusesALengthBelowNineBytes() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.createSalt(8));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.createSalt(0));
    }

    @Test
    public void validWeekPasswordChecksTheFourCharacterClasses() {
        assertTrue(PasswordUtil.validWeekPassword("Abcdef1!"), "8 chars with all four classes");
        assertFalse(PasswordUtil.validWeekPassword("abcdef1!"), "missing the upper case");
        assertFalse(PasswordUtil.validWeekPassword("ABCDEF1!"), "missing the lower case");
        assertFalse(PasswordUtil.validWeekPassword("Abcdefgh!"), "missing the digit");
        assertFalse(PasswordUtil.validWeekPassword("Abcdefg1"), "missing the special char");
        assertFalse(PasswordUtil.validWeekPassword("Ab1!"), "too short");
        assertFalse(PasswordUtil.validWeekPassword(null));
        assertFalse(PasswordUtil.validWeekPassword("  "));
    }
}
