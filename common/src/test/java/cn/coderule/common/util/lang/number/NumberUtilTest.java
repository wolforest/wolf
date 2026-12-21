package cn.coderule.common.util.lang.number;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    public void hasZeroChecksTheActualValue() {
        // a Number whose intValue truncates to 0 is not zero
        assertFalse(NumberUtil.hasZero(0.5d));
        assertFalse(NumberUtil.hasZero(0.0001f));
        assertTrue(NumberUtil.hasZero(0.0d));
        assertTrue(NumberUtil.hasZero(0));
        assertTrue(NumberUtil.hasZero(0L));
        assertTrue(NumberUtil.hasZero(new BigDecimal("0.00")));
        assertFalse(NumberUtil.hasZero(1, 2, 0.5d));
    }

    @Test
    public void addNullContractAndScale() {
        // pinned current behaviour: both null returns null, one null throws NPE,
        // and scale only applies to the BigDecimal + BigDecimal path
        assertNull(NumberUtil.add(null, null));
        assertThrows(NullPointerException.class, () -> NumberUtil.add(1, null));

        assertEquals(new BigDecimal("1.01"), NumberUtil.add(new BigDecimal("1.005"), BigDecimal.ZERO, 2));
        assertEquals(1.005d, NumberUtil.add(1.005d, 0d, 2).doubleValue(), 1e-9);
    }
}
