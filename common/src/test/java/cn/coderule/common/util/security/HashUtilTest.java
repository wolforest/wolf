package cn.coderule.common.util.security;

import cn.coderule.common.util.io.binary.ByteUtil;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class HashUtilTest {

    // RFC 4231-style known answer (Wikipedia HMAC example)
    private static final String HMAC_SHA256_KNOWN_ANSWER =
        "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8";

    // NIST FIPS 180 known answer for SHA-512("abc") / RFC 1321 for MD5("abc")
    private static final byte[] MD5_ABC = {
        (byte) 0x90, 0x01, 0x50, (byte) 0x98, 0x3c, (byte) 0xd2, 0x4f, (byte) 0xb0,
        (byte) 0xd6, (byte) 0x96, 0x3f, 0x7d, 0x28, (byte) 0xe1, 0x7f, 0x72
    };
    private static final String SHA512_ABC =
        "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a"
            + "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f";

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

    @Test
    public void md5BytesIsTheStandardDigest() {
        byte[] data = "abc".getBytes(StandardCharsets.UTF_8);

        assertArrayEquals(MD5_ABC, HashUtil.md5Bytes(data));
        assertEquals(HashUtil.md5(data), ByteUtil.encodeHexString(HashUtil.md5Bytes(data)),
            "the hex of the raw digest is what md5(byte[]) returns");
    }

    @Test
    public void sha512AcceptsBytesAndStrings() {
        byte[] data = "abc".getBytes(StandardCharsets.UTF_8);

        assertEquals(SHA512_ABC, HashUtil.sha512(data));
        assertEquals(HashUtil.sha512("abc"), HashUtil.sha512(data),
            "the string variant hashes the UTF-8 bytes");
    }

    @Test
    public void sha256AndSha1KnownAnswers() {
        // NIST FIPS 180 known answers for "abc"
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HashUtil.sha256("abc"));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HashUtil.sha256("abc".getBytes(StandardCharsets.UTF_8)));
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", HashUtil.sha1("abc"));
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", HashUtil.sha1("abc".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void streamingDigestsMatchTheScalarOnes() throws Exception {
        byte[] data = "abc".getBytes(StandardCharsets.UTF_8);
        java.io.File file = java.nio.file.Files.createTempFile("hash-util", ".bin").toFile();
        java.nio.file.Files.write(file.toPath(), data);

        try {
            assertEquals(HashUtil.md5(data), HashUtil.md5(new ByteArrayInputStream(data)));
            assertEquals(HashUtil.md5(data), HashUtil.md5(file));
            assertEquals(HashUtil.sha1(data), HashUtil.sha1(new ByteArrayInputStream(data)));
            assertEquals(HashUtil.sha1(data), HashUtil.sha1(file));
            assertEquals(HashUtil.sha256(data), HashUtil.sha256(new ByteArrayInputStream(data)));
            assertEquals(HashUtil.sha256(data), HashUtil.sha256(file));
        } finally {
            java.nio.file.Files.deleteIfExists(file.toPath());
        }
    }

    @Test
    public void streamingDigestsLeaveTheCallersStreamOpen() throws Exception {
        TrackedInputStream in = new TrackedInputStream("abc".getBytes(StandardCharsets.UTF_8));

        HashUtil.md5(in);

        assertFalse(in.closed, "the stream is left to the caller");
    }

    private static class TrackedInputStream extends ByteArrayInputStream {
        private boolean closed;

        TrackedInputStream(byte[] data) {
            super(data);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
