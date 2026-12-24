package cn.coderule.common.util.security.password;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PasswordTest {

    @Test
    public void matchComparesTheEncryptedPassword() {
        String salt = Password.createSalt();
        String encrypted = Password.encrypt("secret", salt);

        assertTrue(Password.match("secret", salt, encrypted));
        assertFalse(Password.match("wrong", salt, encrypted));
        assertFalse(Password.match("secret", "other-salt", encrypted));
    }

    @Test
    public void encryptProducesA32CharHexDigest() {
        String encrypted = Password.encrypt("secret", Password.createSalt());
        assertEquals(32, encrypted.length(), "truncated sha512 hex");
        assertTrue(encrypted.matches("[0-9a-f]{32}"));
    }

    @Test
    public void bcryptRoundTrip() {
        String hashed = Password.encryptV2("secret");

        assertTrue(hashed.startsWith("$2a$10$"), "default cost 10: " + hashed);
        assertTrue(Password.matchV2("secret", hashed));
        assertFalse(Password.matchV2("wrong", hashed));
        assertFalse(Password.matchV2("secret", "not-a-hash"), "a malformed hash is false, not an exception");
    }

    @Test
    public void bcryptCostIsConfigurable() {
        String hashed = Password.encryptV2("secret", 12);

        assertTrue(hashed.startsWith("$2a$12$"), "the requested cost lands in the hash: " + hashed);
        assertTrue(Password.matchV2("secret", hashed));
    }

    @Test
    public void oldAndNewHashesAreDifferentWorlds() {
        String salt = Password.createSalt();

        // the legacy digest is a 32-char hex, the BCrypt one a $2a$ string; they never verify each other
        String legacy = Password.encrypt("secret", salt);
        assertFalse(Password.matchV2("secret", legacy));
    }
}
