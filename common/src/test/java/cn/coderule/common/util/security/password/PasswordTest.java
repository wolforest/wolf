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
}
