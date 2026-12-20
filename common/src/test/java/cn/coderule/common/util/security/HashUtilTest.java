package cn.coderule.common.util.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class HashUtilTest {

    // RFC 4231-style known answer (Wikipedia HMAC example)
    private static final String HMAC_SHA256_KNOWN_ANSWER =
        "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8";

    @Test
    public void hmacSha256HexKnownAnswer() {
        assertEquals(HMAC_SHA256_KNOWN_ANSWER,
            HashUtil.hmacSha256Hex("key", "The quick brown fox jumps over the lazy dog"));
        assertEquals(HMAC_SHA256_KNOWN_ANSWER,
            HashUtil.hmacSha256Hex("key".getBytes(StandardCharsets.UTF_8),
                "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void hmacStringAndByteVariantsAgree() {
        String key = "key";
        String data = "what do ya want for nothing?";

        assertEquals(HashUtil.hmacSha512Hex(key, data),
            HashUtil.hmacSha512Hex(key.getBytes(StandardCharsets.UTF_8), data.getBytes(StandardCharsets.UTF_8)));
        assertEquals(128, HashUtil.hmacSha512Hex(key, data).length());
    }
}
