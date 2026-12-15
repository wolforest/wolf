package cn.coderule.common.lang.type.collection.bloomfilter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Probabilistic membership filter: mightContain never reports a false negative,
 * but allows a tunable false positive rate. It accepts String/long/byte[] keys
 * without any funnel boilerplate
 *
 * <p>Contracts:
 * <ul>
 *     <li>put: it returns true when the bit array changed, which means the key was very likely seen for the first time</li>
 *     <li>mightContain: it is a pure query and never sets any bit</li>
 *     <li>key identity: it is the byte encoding of the key, a String is encoded through UTF-8,
 *         a long through 8 big-endian bytes, byte[] is used as is; the same bytes passed
 *         through different overloads denote the same key</li>
 *     <li>no removal: a bloom filter cannot delete a key, rebuild the filter instead</li>
 *     <li>over-inserting beyond expectedInsertions degrades the false positive rate,
 *         expectedFpp() makes the degradation visible</li>
 * </ul>
 *
 * <p>It is thread-safe, the underlying bit array is a lock-free CAS structure
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public interface BloomFilter {

    /**
     * Create a filter sized for expectedInsertions keys at the target false positive rate,
     * memory usage is roughly 1.44 * expectedInsertions * log2(1/fpp) bits
     */
    static BloomFilter of(long expectedInsertions, double fpp) {
        return new DefaultBloomFilter(expectedInsertions, fpp);
    }

    /**
     * Restore a filter written by writeTo,
     * maxBitSize caps the allocated bit array to defend against hostile or corrupted streams
     */
    static BloomFilter readFrom(InputStream in, long maxBitSize) throws IOException {
        return DefaultBloomFilter.readFrom(in, maxBitSize);
    }

    boolean put(String key);

    boolean mightContain(String key);

    boolean put(long key);

    boolean mightContain(long key);

    /**
     * The primitive all other overloads delegate to,
     * the bytes are used as the key identity without further encoding
     */
    boolean putBytes(byte[] key);

    boolean mightContainBytes(byte[] key);

    /**
     * Current estimated false positive rate, it grows as the filter is filled beyond expectation
     */
    double expectedFpp();

    /**
     * Estimated number of distinct keys in the filter, it scans the whole bit array,
     * do not call it on hot paths
     */
    long approximateSize();

    /**
     * Size of the serialized form in bytes, also an upper bound hint for readFrom's maxBitSize
     */
    long serializedSize();

    void writeTo(OutputStream out) throws IOException;
}
