package cn.coderule.common.lang.type.collection.bloomfilter;

import com.google.common.hash.Funnel;
import com.google.common.primitives.Longs;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Thin wrapper delegating to the Guava bloom filter engine,
 * the bit array is a lock-free CAS structure, so all operations are thread-safe
 *
 * <p>The engine hashes the byte encoding of a key: a String is encoded through UTF-8,
 * a long through 8 big-endian bytes, byte[] is used as is
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public class DefaultBloomFilter implements BloomFilter {
    private static final Funnel<byte[]> SINK = (bytes, sink) -> sink.putBytes(bytes);

    private final com.google.common.hash.BloomFilter<byte[]> delegate;

    public DefaultBloomFilter(long expectedInsertions, double fpp) {
        if (expectedInsertions <= 0) {
            throw new IllegalArgumentException("expectedInsertions must be positive: " + expectedInsertions);
        }
        if (fpp <= 0 || fpp >= 1) {
            throw new IllegalArgumentException("fpp must be in (0, 1): " + fpp);
        }
        this.delegate = com.google.common.hash.BloomFilter.create(SINK, expectedInsertions, fpp);
    }

    private DefaultBloomFilter(com.google.common.hash.BloomFilter<byte[]> delegate) {
        this.delegate = delegate;
    }

    public static DefaultBloomFilter readFrom(InputStream in, long maxBitSize) throws IOException {
        Objects.requireNonNull(in, "in is null");
        return new DefaultBloomFilter(com.google.common.hash.BloomFilter.readFrom(in, SINK, maxBitSize));
    }

    @Override
    public boolean put(String key) {
        return putBytes(Objects.requireNonNull(key, "key is null").getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean mightContain(String key) {
        return mightContainBytes(Objects.requireNonNull(key, "key is null").getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean put(long key) {
        return putBytes(Longs.toByteArray(key));
    }

    @Override
    public boolean mightContain(long key) {
        return mightContainBytes(Longs.toByteArray(key));
    }

    @Override
    public boolean putBytes(byte[] key) {
        return delegate.put(Objects.requireNonNull(key, "key is null"));
    }

    @Override
    public boolean mightContainBytes(byte[] key) {
        return delegate.mightContain(Objects.requireNonNull(key, "key is null"));
    }

    @Override
    public double expectedFpp() {
        return delegate.expectedFpp();
    }

    @Override
    public long approximateSize() {
        return delegate.approximateElementCount();
    }

    @Override
    public long serializedSize() {
        return delegate.serializedSize();
    }

    @Override
    public void writeTo(OutputStream out) throws IOException {
        delegate.writeTo(out);
    }
}
