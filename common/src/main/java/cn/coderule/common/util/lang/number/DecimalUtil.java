package cn.coderule.common.util.lang.number;

import cn.coderule.common.lang.exception.lang.IllegalArgumentException;
import cn.hutool.core.convert.NumberChineseFormatter;
import cn.hutool.core.util.NumberUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.util.Objects;

/**
 * com.wolf.common.util.finance
 *
 * @author Wingle
 * @since 2020/1/16 5:03 下午
 **/
public class DecimalUtil {
    private static final DecimalFormat DECIMAL_6 = new DecimalFormat("### ###.######");
    private static final DecimalFormat DECIMAL_4 = new DecimalFormat("### ###.####");
    private static final DecimalFormat DECIMAL_2 = new DecimalFormat("### ###.##");

    public static BigDecimal scale(BigDecimal num, int scale) {
        if (scale <= 0 || scale >= 100) {
            return num;
        }

        return num.setScale(scale, RoundingMode.HALF_UP);
    }

    public static String to2point(BigDecimal num) {
        return DECIMAL_2.format(num);
    }

    public static String toString(BigDecimal num, int scale) {
        return scale(num, scale).toString();
    }

    public static long toLong(BigDecimal num) {
        return num.setScale(0, RoundingMode.HALF_UP).longValue();
    }

    public static int toInt(BigDecimal num) {
        return num.setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /**
     * if bigDecimal1 &gt; bigDecimal2 return true
     *
     * @param bigDecimal1 num1 l1
     * @param bigDecimal2 num2 l2
     * @return bool
     */
    public static boolean isGreater(BigDecimal bigDecimal1, BigDecimal bigDecimal2) {
        if (null == bigDecimal1 || null == bigDecimal2) {
            throw new IllegalArgumentException("decimal arguments must not be null");
        }

        return bigDecimal1.compareTo(bigDecimal2) > 0;
    }

    /**
     * if bigDecimal1 &gt;= bigDecimal2 return true
     *
     * @param bigDecimal1 num1 l1
     * @param bigDecimal2 num2 l2
     * @return bool
     */
    public static boolean isGreaterOrEqual(BigDecimal bigDecimal1, BigDecimal bigDecimal2) {
        if (null == bigDecimal1 || null == bigDecimal2) {
            throw new IllegalArgumentException("decimal arguments must not be null");
        }

        return bigDecimal1.compareTo(bigDecimal2) >= 0;
    }

    /**
     * if bigDecimal1 &lt; bigDecimal2 return true
     *
     * @param bigDecimal1 num1
     * @param bigDecimal2 num2
     * @return bool
     */
    public static boolean isLess(BigDecimal bigDecimal1, BigDecimal bigDecimal2) {
        if (null == bigDecimal1 || null == bigDecimal2) {
            throw new IllegalArgumentException("decimal arguments must not be null");
        }

        return bigDecimal1.compareTo(bigDecimal2) < 0;
    }

    /**
     * if bigDecimal1 &lt;= bigDecimal2 return true
     *
     * @param bigDecimal1 num1
     * @param bigDecimal2 num2
     * @return bool
     */
    public static boolean isLessOrEqual(BigDecimal bigDecimal1, BigDecimal bigDecimal2) {
        if (null == bigDecimal1 || null == bigDecimal2) {
            throw new IllegalArgumentException("decimal arguments must not be null");
        }

        return bigDecimal1.compareTo(bigDecimal2) <= 0;
    }

    /**
     * if bigDecimal1 equal to bigDecimal2 return true
     *
     * @param bigDecimal1 num1
     * @param bigDecimal2 num2
     * @return bool
     */
    public static boolean isEqual(BigDecimal bigDecimal1, BigDecimal bigDecimal2) {
        if (Objects.equals(bigDecimal1, bigDecimal2)) {
            return true;
        }
        if (bigDecimal1 == null || bigDecimal2 == null) {
            return false;
        }

        return bigDecimal1.compareTo(bigDecimal2) == 0;
    }

    // ---------- hutool thin wrappers: NumberUtil (BigDecimal arithmetic, null treated as 0) ----------
    public static BigDecimal add(Number... numbers) {
        return NumberUtil.add(numbers);
    }

    public static BigDecimal sub(Number... numbers) {
        return NumberUtil.sub(numbers);
    }

    public static BigDecimal mul(Number... numbers) {
        return NumberUtil.mul(numbers);
    }

    /** 10 decimal places, HALF_UP */
    public static BigDecimal div(Number a, Number b) {
        return NumberUtil.div(a, b);
    }

    public static BigDecimal div(Number a, Number b, int scale) {
        return NumberUtil.div(a, b, scale);
    }

    public static BigDecimal div(Number a, Number b, int scale, RoundingMode mode) {
        return NumberUtil.div(a, b, scale, mode);
    }

    /** HALF_UP when no mode is given */
    public static BigDecimal round(BigDecimal num, int scale) {
        return NumberUtil.round(num, scale);
    }

    public static BigDecimal round(BigDecimal num, int scale, RoundingMode mode) {
        return NumberUtil.round(num, scale, mode);
    }

    public static String roundStr(double num, int scale) {
        return NumberUtil.roundStr(num, scale);
    }

    public static String roundStr(String numStr, int scale) {
        return NumberUtil.roundStr(numStr, scale);
    }

    /** 0.1256 with scale 1 → "12.6%" */
    public static String formatPercent(double ratio, int scale) {
        return NumberUtil.formatPercent(ratio, scale);
    }

    /**
     * amount in Chinese capital words: 1234.56 → 壹仟贰佰叁拾肆元伍角陆分. hutool's money
     * formatting goes through double, so amounts beyond 2^53 lose cent precision.
     */
    public static String toChineseAmount(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        return NumberChineseFormatter.format(amount.doubleValue(), true, true);
    }
}
