package cn.coderule.common.lang.type.collection.bloomfilter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BloomFilterTest {

    private static void fillStrings(BloomFilter filter, int count, String prefix) {
        for (int i = 0; i < count; i++) {
            filter.put(prefix + i);
        }
    }

    @Test
    public void noFalseNegativesOnAllOverloads() {
        BloomFilter filter = BloomFilter.of(10000, 0.01);
        for (int i = 0; i < 10000; i++) {
            filter.put("key-" + i);
            filter.put(100000000L + i);
            filter.putBytes(new byte[]{(byte) i, (byte) (i >>> 8)});
        }

        for (int i = 0; i < 10000; i++) {
            assertTrue(filter.mightContain("key-" + i), "false negative on string: " + i);
            assertTrue(filter.mightContain(100000000L + i), "false negative on long: " + i);
            assertTrue(filter.mightContainBytes(new byte[]{(byte) i, (byte) (i >>> 8)}),
                "false negative on bytes: " + i);
        }
    }

    @Test
    public void falsePositiveRateBoundedAtTwiceTarget() {
        BloomFilter filter = BloomFilter.of(10000, 0.01);
        fillStrings(filter, 10000, "key-");

        int falsePositives = 0;
        for (int i = 0; i < 10000; i++) {
            if (filter.mightContain("absent-" + i)) {
                falsePositives++;
            }
        }
        assertTrue(falsePositives <= 200, "too many false positives: " + falsePositives);
    }

    @Test
    public void putReturnsTrueOnlyOnFirstSight() {
        BloomFilter filter = BloomFilter.of(100, 0.01);

        assertTrue(filter.put("key-0"));
        assertFalse(filter.put("key-0"));
        assertTrue(filter.put("key-1"));
        assertFalse(filter.mightContain("key-2"));
        assertTrue(filter.put("key-2"));
        assertFalse(filter.put("key-2"));
    }

    @Test
    public void mightContainNeverSetsBits() {
        BloomFilter filter = BloomFilter.of(1000, 0.01);

        // querying absent keys must leave the bit array untouched
        double fppBeforeQueries = filter.expectedFpp();
        for (int i = 0; i < 1000; i++) {
            filter.mightContain("fresh-" + i);
        }
        assertEquals(fppBeforeQueries, filter.expectedFpp(), 0.0, "mightContain must not set any bit");

        // put must actually change bits: the first put on an empty filter always does
        assertTrue(filter.put("first-key"), "first put on an empty filter must set bits");
        assertTrue(filter.expectedFpp() > fppBeforeQueries);
    }

    @Test
    public void byteEncodingIsTheKeyIdentity() {
        BloomFilter filter = BloomFilter.of(1000, 0.01);

        // 0x3132333435363738L big-endian is exactly the ASCII string "12345678"
        assertTrue(filter.put("12345678"));
        assertTrue(filter.mightContain(0x3132333435363738L));
        assertTrue(filter.mightContainBytes("12345678".getBytes(StandardCharsets.UTF_8)));

        assertTrue(filter.putBytes("id-7".getBytes(StandardCharsets.UTF_8)));
        assertTrue(filter.mightContain("id-7"));
    }

    @Test
    public void expectedFppStaysNearTargetWhenFilledToExpectation() {
        BloomFilter filter = BloomFilter.of(10000, 0.01);
        fillStrings(filter, 10000, "key-");

        assertTrue(filter.expectedFpp() < 0.02, "fpp degraded too far: " + filter.expectedFpp());
    }

    @Test
    public void approximateSizeWithinTolerance() {
        BloomFilter filter = BloomFilter.of(10000, 0.01);
        fillStrings(filter, 10000, "key-");

        long size = filter.approximateSize();
        assertTrue(size >= 8500 && size <= 11500, "size estimate out of tolerance: " + size);
    }

    @Test
    public void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(0, 0.01));
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(-1, 0.01));
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(100, 0));
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(100, -0.01));
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(100, 1));
        assertThrows(IllegalArgumentException.class, () -> BloomFilter.of(100, 1.01));
    }

    @Test
    public void nullKeysRejected() {
        BloomFilter filter = BloomFilter.of(100, 0.01);

        assertThrows(NullPointerException.class, () -> filter.put((String) null));
        assertThrows(NullPointerException.class, () -> filter.mightContain((String) null));
        assertThrows(NullPointerException.class, () -> filter.putBytes(null));
        assertThrows(NullPointerException.class, () -> filter.mightContainBytes(null));
    }

    @Test
    public void writeToReadFromRoundTrip() throws IOException {
        BloomFilter filter = BloomFilter.of(2000, 0.01);
        fillStrings(filter, 1000, "key-");
        fillStrings(filter, 1000, "id-");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        filter.writeTo(out);

        BloomFilter restored = BloomFilter.readFrom(
            new ByteArrayInputStream(out.toByteArray()), filter.serializedSize() * 8);

        for (int i = 0; i < 1000; i++) {
            assertTrue(restored.mightContain("key-" + i));
            assertTrue(restored.mightContain("id-" + i));
        }

        int falsePositives = 0;
        for (int i = 0; i < 100; i++) {
            if (restored.mightContain("absent-" + i)) {
                falsePositives++;
            }
        }
        assertTrue(falsePositives <= 5, "restored filter reports unexpected false positives: " + falsePositives);
        assertEquals(filter.serializedSize(), restored.serializedSize());
    }
}
