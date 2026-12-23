package cn.coderule.common.util.io.codec;

import java.util.Map;
import java.util.Objects;
import org.apache.fory.Fory;
import org.apache.fory.ThreadSafeFory;
import org.apache.fory.config.Language;

/**
 * Binary serialization utility backed by Apache Fory.
 *
 * <p>The shared {@link ThreadSafeFory} keeps one Fory instance per thread, so the methods are
 * safe to call from multiple threads. Class registration is disabled to allow serializing any
 * POJO without pre-registering it; never deserialize bytes from an untrusted source.
 */
public class SerializeUtil {

    private static final ThreadSafeFory FORY = Fory.builder()
        .withLanguage(Language.JAVA)
        .requireClassRegistration(false)
        .buildThreadLocalFory();

    private SerializeUtil() {
    }

    public static byte[] serialize(Object obj) {
        if (obj == null) {
            return null;
        }
        return FORY.serialize(obj);
    }

    @SuppressWarnings("unchecked")
    public static <T> T deserialize(byte[] data) {
        if (data == null) {
            return null;
        }
        return (T) FORY.deserialize(data);
    }

    public static <T> T deserialize(byte[] data, Class<T> clazz) {
        if (data == null) {
            return null;
        }
        Objects.requireNonNull(clazz, "clazz");
        return FORY.deserialize(data, clazz);
    }

    public static <T> T copy(T obj) {
        if (obj == null) {
            return null;
        }
        return FORY.copy(obj);
    }

    /**
     * Serializes a {@code Map<String, String>}.
     */
    public static byte[] serializeStringMap(Map<String, String> map) {
        return serialize(map);
    }

    public static Map<String, String> deserializeStringMap(byte[] data) {
        return deserialize(data);
    }

    /**
     * Serializes a {@code Map<String, Integer>}.
     */
    public static byte[] serializeIntegerMap(Map<String, Integer> map) {
        return serialize(map);
    }

    public static Map<String, Integer> deserializeIntegerMap(byte[] data) {
        return deserialize(data);
    }

    /**
     * Serializes a {@code Map<String, Long>}.
     */
    public static byte[] serializeLongMap(Map<String, Long> map) {
        return serialize(map);
    }

    public static Map<String, Long> deserializeLongMap(byte[] data) {
        return deserialize(data);
    }
}
