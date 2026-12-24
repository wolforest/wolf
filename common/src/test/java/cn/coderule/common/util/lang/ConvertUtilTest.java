package cn.coderule.common.util.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class ConvertUtilTest {

    @Test
    public void toIntIsForgivingOnFormatsAndSilentOnGarbage() {
        assertEquals(1234, ConvertUtil.toInt("1,234"), "thousand separators are accepted");
        assertEquals(12, ConvertUtil.toInt(" 12 "));
        assertEquals(12, ConvertUtil.toInt(12.9), "decimals truncate");
        assertNull(ConvertUtil.toInt("abc"), "garbage converts to null, no exception");
        assertEquals(-1, ConvertUtil.toInt("abc", -1));
        assertNull(ConvertUtil.toInt(""));
        assertNull(ConvertUtil.toInt(null));
    }

    @Test
    public void toStrAndToBool() {
        assertEquals("12", ConvertUtil.toString(12L));
        assertNull(ConvertUtil.toString(null));
        assertEquals("none", ConvertUtil.toString(null, "none"));

        assertEquals(true, ConvertUtil.toBool("1"));
        assertEquals(true, ConvertUtil.toBool("true"));
        assertEquals(false, ConvertUtil.toBool("off"));
        assertEquals(false, ConvertUtil.toBool("maybe"), "an unrecognized value is false, not null");
        assertNull(ConvertUtil.toBool(null));
    }

    @Test
    public void toLongAndToBigDecimal() {
        assertEquals(1234L, ConvertUtil.toLong("1,234"));
        assertEquals(0L, ConvertUtil.toLong("abc", 0L));
        assertEquals(new BigDecimal("12.9"), ConvertUtil.toBigDecimal(12.9));
        assertNull(ConvertUtil.toBigDecimal("nope"));
    }

    @Test
    public void toEnumMatchesTheExactNameOrTheOrdinal() {
        assertEquals(DayOfWeek.MONDAY, ConvertUtil.toEnum(DayOfWeek.class, "MONDAY"), "exact name");
        assertEquals(DayOfWeek.MONDAY, ConvertUtil.toEnum(DayOfWeek.class, 1), "ordinal number");
        assertNull(ConvertUtil.toEnum(DayOfWeek.class, "monday"), "not case-insensitive");
        assertNull(ConvertUtil.toEnum(DayOfWeek.class, "xxx"));
        assertEquals(DayOfWeek.FRIDAY, ConvertUtil.toEnum(DayOfWeek.class, "xxx", DayOfWeek.FRIDAY));
    }

    @Test
    public void toLocalDateTimeAcceptsAnIsoStringAndEpochMilli() {
        assertEquals(LocalDateTime.of(2024, 1, 2, 3, 4, 5), ConvertUtil.toLocalDateTime("2024-01-02T03:04:05"));
        assertEquals(java.time.Instant.ofEpochMilli(1000L).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime(),
            ConvertUtil.toLocalDateTime(1000L), "an epoch-milli is read in the system zone");
        assertNull(ConvertUtil.toLocalDateTime("nope"));
    }

    @Test
    public void toDBCAndToSBCAreInverse() {
        assertEquals("123ABC", ConvertUtil.toDBC("１２３ＡＢＣ"));
        assertEquals("１２３ＡＢＣ", ConvertUtil.toSBC("123ABC"));
    }

    @Test
    public void convertIsTheGenericEntry() {
        assertEquals(42, ConvertUtil.convert(Integer.class, "42"));
        assertThrows(RuntimeException.class, () -> ConvertUtil.convert(Integer.class, "nope"));
    }

    @Test
    public void typedGettersOnAMapStayConsistentWithTheDirectConverts() {
        Map<String, Object> map = Map.of("a", "12", "b", true);

        assertEquals(12, ConvertUtil.toInt(map.get("a")));
        assertEquals(Boolean.TRUE, ConvertUtil.toBool(map.get("b")));
        assertSame(Integer.class, ConvertUtil.convert(Integer.class, map.get("a")).getClass());
    }
}
