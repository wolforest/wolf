package cn.coderule.common.util.lang.number;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class NumberUtilTest {

    @Test
    public void numberUtilsWrappers() {
        assertEquals(42, NumberUtil.toInt("42"));
        assertEquals(0, NumberUtil.toInt("x"));
        assertEquals(-1, NumberUtil.toInt("x", -1));

        assertEquals(42L, NumberUtil.toLong("42", 0L));
        assertEquals(0L, NumberUtil.toLong(null));

        assertEquals(1.5d, NumberUtil.toDouble("1.5"), 0.0001);
        assertEquals(9.9d, NumberUtil.toDouble("bad", 9.9d), 0.0001);
        assertEquals(3.0d, NumberUtil.toDouble(new BigDecimal("3")), 0.0001);
        assertEquals(7.7d, NumberUtil.toDouble((BigDecimal) null, 7.7d), 0.0001);

        assertEquals((byte) 3, NumberUtil.toByte("3", (byte) 0));
        assertEquals((short) 4, NumberUtil.toShort("4", (short) 0));
    }
}
