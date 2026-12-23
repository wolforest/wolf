package cn.coderule.common.util.io;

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
public class ForyUtil {

    private static final ThreadSafeFory FORY = Fory.builder()
        .withLanguage(Language.JAVA)
        .requireClassRegistration(false)
        .buildThreadLocalFory();

    private ForyUtil() {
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
}
