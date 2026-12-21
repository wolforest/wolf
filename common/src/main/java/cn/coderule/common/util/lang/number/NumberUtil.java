package cn.coderule.common.util.lang.number;

import java.math.BigDecimal;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * com.wolf.common.util.lang
 *
 * @author Wingle
 * @since 2020/2/12 12:19 下午
 **/
public class NumberUtil {
    public static Number add(Number a, Number b) {
        return add(a, b, 4);
    }

    /**
     * Sums two numbers.
     *
     * <p>The scale only applies when both operands are BigDecimal; the other type combinations
     * return the plain sum in the wider of the two types, ignoring the scale. Two null operands
     * return null, a single null operand throws NullPointerException.
     */
    public static Number add(Number a, Number b, int scale) {
        if(a instanceof BigDecimal && b instanceof BigDecimal) {
            BigDecimal result = ((BigDecimal) a).add((BigDecimal) b);
            return DecimalUtil.scale(result, scale);
        } else if(a instanceof Double || b instanceof Double) {
            return a.doubleValue() + b.doubleValue();
        } else if(a instanceof Float || b instanceof Float) {
            return a.floatValue() + b.floatValue();
        } else if(a instanceof Long || b instanceof Long) {
            return a.longValue() + b.longValue();
        } else if(a instanceof Integer || b instanceof Integer) {
            return a.intValue() + b.intValue();
        } else if(a instanceof Short || b instanceof Short) {
            return a.intValue() + b.intValue();
        } else if(a instanceof Byte || b instanceof Byte) {
            return a.intValue() + b.intValue();
        }

        return null;
    }

    public static boolean hasZero(Number... arr) {
        for (Number i : arr) {
            // compare as double: an intValue() truncation would report 0.5 as zero
            if (i.doubleValue() == 0d) {
                return true;
            }
        }

        return false;
    }

    // ---------- commons-lang3 thin wrappers: NumberUtils ----------
    public static int toInt(String str) {
        return NumberUtils.toInt(str);
    }

    public static int toInt(String str, int defaultValue) {
        return NumberUtils.toInt(str, defaultValue);
    }

    public static long toLong(String str) {
        return NumberUtils.toLong(str);
    }

    public static long toLong(String str, long defaultValue) {
        return NumberUtils.toLong(str, defaultValue);
    }

    public static float toFloat(String str) {
        return NumberUtils.toFloat(str);
    }

    public static float toFloat(String str, float defaultValue) {
        return NumberUtils.toFloat(str, defaultValue);
    }

    public static double toDouble(String str) {
        return NumberUtils.toDouble(str);
    }

    public static double toDouble(String str, double defaultValue) {
        return NumberUtils.toDouble(str, defaultValue);
    }

    public static short toShort(String str) {
        return NumberUtils.toShort(str);
    }

    public static short toShort(String str, short defaultValue) {
        return NumberUtils.toShort(str, defaultValue);
    }

    public static byte toByte(String str) {
        return NumberUtils.toByte(str);
    }

    public static byte toByte(String str, byte defaultValue) {
        return NumberUtils.toByte(str, defaultValue);
    }

    public static double toDouble(BigDecimal value) {
        return NumberUtils.toDouble(value);
    }

    public static double toDouble(BigDecimal value, double defaultValue) {
        return NumberUtils.toDouble(value, defaultValue);
    }
}
