package cn.coderule.common.util.lang;

import cn.hutool.core.convert.Convert;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lenient value conversion from any Object to a target type.
 *
 * <p>The scalar conversions never throw: an unparseable value comes back as null, or as the
 * given default. They are forgiving on formats: "1,234" converts to 1234, " 12 " trims,
 * booleans accept "true"/"false"/"1"/"0"/"yes"/"on", anything unrecognized comes back as false
 * and null as null. {@link #convert(Class, Object)} is the generic entry and throws
 * {@code ConvertException} when the value cannot be converted.
 */
public class ConvertUtil {

    public static String toString(Object value) {
        return Convert.toStr(value);
    }

    public static String toString(Object value, String defaultValue) {
        return Convert.toStr(value, defaultValue);
    }

    public static Integer toInt(Object value) {
        return Convert.toInt(value);
    }

    public static Integer toInt(Object value, Integer defaultValue) {
        return Convert.toInt(value, defaultValue);
    }

    public static Long toLong(Object value) {
        return Convert.toLong(value);
    }

    public static Long toLong(Object value, Long defaultValue) {
        return Convert.toLong(value, defaultValue);
    }

    public static Double toDouble(Object value) {
        return Convert.toDouble(value);
    }

    public static Double toDouble(Object value, Double defaultValue) {
        return Convert.toDouble(value, defaultValue);
    }

    public static Boolean toBool(Object value) {
        return Convert.toBool(value);
    }

    public static Boolean toBool(Object value, Boolean defaultValue) {
        return Convert.toBool(value, defaultValue);
    }

    public static BigDecimal toBigDecimal(Object value) {
        return Convert.toBigDecimal(value);
    }

    public static BigDecimal toBigDecimal(Object value, BigDecimal defaultValue) {
        return Convert.toBigDecimal(value, defaultValue);
    }

    /** matches the enum by its exact name, or by the ordinal number; anything else comes back as null */
    public static <T extends Enum<T>> T toEnum(Class<T> enumClass, Object value) {
        return Convert.toEnum(enumClass, value);
    }

    public static <T extends Enum<T>> T toEnum(Class<T> enumClass, Object value, T defaultValue) {
        return Convert.toEnum(enumClass, value, defaultValue);
    }

    /** accepts LocalDateTime, Date, epoch-milli in the system zone, and ISO-8601 strings */
    public static LocalDateTime toLocalDateTime(Object value) {
        return Convert.toLocalDateTime(value);
    }

    /** full-width characters and letters to half-width: "１２３ＡＢＣ" → "123ABC" */
    public static String toDBC(String text) {
        return Convert.toDBC(text);
    }

    /** half-width to full-width, the counterpart of {@link #toDBC(String)} */
    public static String toSBC(String text) {
        return Convert.toSBC(text);
    }

    /** the generic entry; throws ConvertException when the conversion is impossible */
    public static <T> T convert(Class<T> targetClass, Object value) {
        return Convert.convert(targetClass, value);
    }
}
