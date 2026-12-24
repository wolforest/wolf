package cn.coderule.common.util.lang;

import cn.coderule.common.util.lang.number.DecimalUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;


public class DecimalUtilTest {
    @Test
    public void testIsGreater() {
        Assertions.assertTrue(DecimalUtil.isGreater(new BigDecimal(2), new BigDecimal(1)));

        Assertions.assertFalse(DecimalUtil.isGreater(new BigDecimal(1), new BigDecimal(1)));
        Assertions.assertFalse(DecimalUtil.isGreater(new BigDecimal(1), new BigDecimal(2)));
    }

    @Test
    public void testIsGreaterOrEqual() {
        Assertions.assertTrue(DecimalUtil.isGreaterOrEqual(new BigDecimal(2), new BigDecimal(1)));
        Assertions.assertTrue(DecimalUtil.isGreaterOrEqual(new BigDecimal(1), new BigDecimal(1)));

        Assertions.assertFalse(DecimalUtil.isGreaterOrEqual(new BigDecimal(1), new BigDecimal(2)));
    }

    @Test
    public void testIsLess() {
        Assertions.assertTrue(DecimalUtil.isLess(new BigDecimal(1), new BigDecimal(2)));

        Assertions.assertFalse(DecimalUtil.isLess(new BigDecimal(1), new BigDecimal(1)));
        Assertions.assertFalse(DecimalUtil.isLess(new BigDecimal(2), new BigDecimal(1)));
    }

    @Test
    public void testIsLessOrEqual() {
        Assertions.assertTrue(DecimalUtil.isLessOrEqual(new BigDecimal(1), new BigDecimal(2)));
        Assertions.assertTrue(DecimalUtil.isLessOrEqual(new BigDecimal(1), new BigDecimal(1)));

        Assertions.assertFalse(DecimalUtil.isLessOrEqual(new BigDecimal(2), new BigDecimal(1)));
    }

    @Test
    public void testIsEqual() {
        BigDecimal one = BigDecimal.ONE;
        Assertions.assertTrue(DecimalUtil.isEqual(one, one));
        Assertions.assertTrue(DecimalUtil.isEqual(new BigDecimal(1), new BigDecimal(1)));

        Assertions.assertFalse(DecimalUtil.isEqual(new BigDecimal(2), new BigDecimal(1)));
        Assertions.assertFalse(DecimalUtil.isEqual(new BigDecimal(1), null));
        Assertions.assertFalse(DecimalUtil.isEqual(null, new BigDecimal(1)));
    }

    @Test
    public void nullArgumentThrowsIllegalArgumentException() {
        Class expected = cn.coderule.common.lang.exception.lang.IllegalArgumentException.class;

        Assertions.assertThrows(expected, () -> DecimalUtil.isGreater(null, BigDecimal.ONE));
        Assertions.assertThrows(expected, () -> DecimalUtil.isGreater(BigDecimal.ONE, null));
        Assertions.assertThrows(expected, () -> DecimalUtil.isGreaterOrEqual(null, BigDecimal.ONE));
        Assertions.assertThrows(expected, () -> DecimalUtil.isGreaterOrEqual(BigDecimal.ONE, null));
        Assertions.assertThrows(expected, () -> DecimalUtil.isLess(null, BigDecimal.ONE));
        Assertions.assertThrows(expected, () -> DecimalUtil.isLess(BigDecimal.ONE, null));
        Assertions.assertThrows(expected, () -> DecimalUtil.isLessOrEqual(null, BigDecimal.ONE));
        Assertions.assertThrows(expected, () -> DecimalUtil.isLessOrEqual(BigDecimal.ONE, null));
    }

    @Test
    public void arithmeticTreatsNullAsZeroAndKeepsPrecision() {
        Assertions.assertEquals(new BigDecimal("3"), DecimalUtil.add(new BigDecimal("1"), new BigDecimal("2")));
        Assertions.assertEquals(new BigDecimal("1"), DecimalUtil.add(null, new BigDecimal("1")));
        Assertions.assertEquals(new BigDecimal("3"), DecimalUtil.sub(new BigDecimal("5"), new BigDecimal("2")));
        Assertions.assertEquals(new BigDecimal("0.02"), DecimalUtil.mul(new BigDecimal("0.1"), new BigDecimal("0.2")));
    }

    @Test
    public void divisionScalesAndRoundsHalfUp() {
        Assertions.assertEquals(0, new BigDecimal("0.3333333333").compareTo(DecimalUtil.div(1L, 3L)), "the default scale is 10");
        Assertions.assertEquals(0, new BigDecimal("3.33").compareTo(DecimalUtil.div(10, 3, 2)));
        Assertions.assertEquals(0, new BigDecimal("3.34").compareTo(DecimalUtil.div(10, 3, 2, java.math.RoundingMode.CEILING)));
    }

    @Test
    public void roundingAndPercent() {
        Assertions.assertEquals(0, new BigDecimal("2.68").compareTo(DecimalUtil.round(new BigDecimal("2.675"), 2)));
        Assertions.assertEquals(0, new BigDecimal("2.67").compareTo(DecimalUtil.round(new BigDecimal("2.675"), 2, java.math.RoundingMode.DOWN)));
        Assertions.assertEquals("2.68", DecimalUtil.roundStr(2.675, 2));
        Assertions.assertEquals("12.6%", DecimalUtil.formatPercent(0.1256, 1));
    }

    @Test
    public void toChineseAmountFormatsMoney() {
        Assertions.assertEquals("壹仟贰佰叁拾肆元伍角陆分", DecimalUtil.toChineseAmount(new BigDecimal("1234.56")));
        Assertions.assertEquals("壹佰元整", DecimalUtil.toChineseAmount(new BigDecimal("100.00")));
        Assertions.assertThrows(java.lang.NullPointerException.class, () -> DecimalUtil.toChineseAmount(null));
    }
}
