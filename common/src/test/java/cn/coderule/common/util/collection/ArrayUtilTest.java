package cn.coderule.common.util.collection;

import cn.coderule.common.util.collection.ArrayUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * com.wolf.common.util.collection
 *
 * @author Wingle
 * @since 2026/12/19
 **/
public class ArrayUtilTest {

    @Test
    public void isEmptyForEveryArrayType() {
        assertTrue(ArrayUtil.isEmpty((boolean[]) null));
        assertTrue(ArrayUtil.isEmpty(new boolean[0]));
        assertFalse(ArrayUtil.isEmpty(new boolean[]{true}));

        assertTrue(ArrayUtil.isEmpty((byte[]) null));
        assertFalse(ArrayUtil.isEmpty(new byte[]{1}));

        assertTrue(ArrayUtil.isEmpty((char[]) null));
        assertFalse(ArrayUtil.isEmpty(new char[]{'a'}));

        assertTrue(ArrayUtil.isEmpty((double[]) null));
        assertFalse(ArrayUtil.isEmpty(new double[]{1d}));

        assertTrue(ArrayUtil.isEmpty((float[]) null));
        assertFalse(ArrayUtil.isEmpty(new float[]{1f}));

        assertTrue(ArrayUtil.isEmpty((int[]) null));
        assertFalse(ArrayUtil.isEmpty(new int[]{1}));

        assertTrue(ArrayUtil.isEmpty((short[]) null));
        assertFalse(ArrayUtil.isEmpty(new short[]{1}));

        assertTrue(ArrayUtil.isEmpty((Object[]) null));
        // a one-element array holding null is not an empty array
        assertFalse(ArrayUtil.isEmpty(new String[]{null}));
        assertFalse(ArrayUtil.isEmpty(new String[]{"a"}));
    }

    @Test
    public void notEmptyIsNullSafe() {
        assertFalse(ArrayUtil.notEmpty((String[]) null));
        assertFalse(ArrayUtil.notEmpty(new String[0]));
        assertTrue(ArrayUtil.notEmpty(new String[]{"a"}));
        assertTrue(ArrayUtil.notEmpty(new String[]{null}));
    }

    @Test
    public void inArrayUsesTargetEquals() {
        assertTrue(ArrayUtil.inArray("a", "a", "b"));
        assertFalse(ArrayUtil.inArray("c", "a", "b"));
        assertTrue(ArrayUtil.inArray(1, 1, 2));
        assertFalse(ArrayUtil.inArray("1", 1, 2));

        // null handling
        assertFalse(ArrayUtil.inArray("a"));
        assertFalse(ArrayUtil.inArray("a", (String[]) null));
        assertTrue(ArrayUtil.inArray(null, "a", null));
        assertFalse(ArrayUtil.inArray(null, "a", "b"));
        assertFalse(ArrayUtil.inArray("a", null, "b"));

        // the target's equals is the one consulted
        Object anyEquals = new Object() {
            @Override
            public boolean equals(Object o) {
                return true;
            }

            @Override
            public int hashCode() {
                return 1;
            }
        };
        assertTrue(ArrayUtil.inArray(anyEquals, "a"));
        assertFalse(ArrayUtil.inArray("a", anyEquals));
    }

    @Test
    public void notInArrayIsNegation() {
        assertTrue(ArrayUtil.notInArray("c", "a", "b"));
        assertTrue(ArrayUtil.notInArray("a"));
        assertTrue(ArrayUtil.notInArray("a", (String[]) null));
        assertFalse(ArrayUtil.notInArray("a", "b", "a"));
    }

    @Test
    public void arrayUtilsWrappers() {
        // long[] was the missing primitive overload
        assertTrue(ArrayUtil.isEmpty((long[]) null));
        assertTrue(ArrayUtil.isEmpty(new long[0]));
        assertFalse(ArrayUtil.isEmpty(new long[]{1L}));

        assertArrayEquals(new String[]{"a", "b", "c"}, ArrayUtil.addAll(new String[]{"a"}, "b", "c"));
        assertArrayEquals(new String[]{"a", "x", "b"}, ArrayUtil.insert(1, new String[]{"a", "b"}, "x"));
        assertArrayEquals(new String[]{"b", "c"}, ArrayUtil.subarray(new String[]{"a", "b", "c"}, 1, 3));
        // endIndex clamps to the array length
        assertArrayEquals(new String[]{"b", "c"}, ArrayUtil.subarray(new String[]{"a", "b", "c"}, 1, 4));

        String[] array = new String[]{"a", "b"};
        ArrayUtil.reverse(array);
        assertArrayEquals(new String[]{"b", "a"}, array);
        ArrayUtil.swap(array, 0, 1);
        assertArrayEquals(new String[]{"a", "b"}, array);

        assertEquals(1, ArrayUtil.indexOf(new String[]{"a", "b", "a"}, "b"));
        assertEquals(-1, ArrayUtil.indexOf(new String[]{"a"}, "b"));
        assertEquals(2, ArrayUtil.lastIndexOf(new String[]{"a", "b", "a"}, "a"));

        assertArrayEquals(new String[]{"a", "c"}, ArrayUtil.remove(new String[]{"a", "b", "c"}, 1));
        assertArrayEquals(new String[]{"a", "c"}, ArrayUtil.removeElement(new String[]{"a", "b", "c"}, "b"));

        assertEquals(3, ArrayUtil.getLength(new String[]{"a", "b", "c"}));
        assertEquals(0, ArrayUtil.getLength(null));
        assertTrue(ArrayUtil.isSameLength(new long[]{1, 2}, new long[]{3, 4}));
        assertFalse(ArrayUtil.isSameLength(new long[]{1}, new long[]{}));

        // nullToEmpty never returns null: null becomes an empty array
        assertEquals(0, ArrayUtil.nullToEmpty((String[]) null).length);
        assertEquals(0, ArrayUtil.nullToEmpty(new String[0]).length);
        assertEquals(0, ArrayUtil.nullToEmpty((Long[]) null).length);
        assertEquals(1, ArrayUtil.nullToEmpty(new Long[]{1L}).length);
    }

    @Test
    public void primitiveContains() {
        assertTrue(ArrayUtil.contains(new int[]{1, 2}, 2));
        assertFalse(ArrayUtil.contains(new int[]{1}, 2));
        assertTrue(ArrayUtil.contains(new long[]{1L}, 1L));
        assertTrue(ArrayUtil.contains(new byte[]{1}, (byte) 1));
        assertTrue(ArrayUtil.contains(new short[]{1}, (short) 1));
        assertTrue(ArrayUtil.contains(new char[]{'a'}, 'a'));
        assertTrue(ArrayUtil.contains(new double[]{1.5}, 1.5));
        assertTrue(ArrayUtil.contains(new float[]{1.5f}, 1.5f));
        assertTrue(ArrayUtil.contains(new boolean[]{true}, true));
        assertFalse(ArrayUtil.contains(new boolean[0], true));
    }

    @Test
    public void primitiveMaxAndMin() {
        assertEquals(3, ArrayUtil.max(1, 3, 2));
        assertEquals(1, ArrayUtil.min(3, 1, 2));
        assertEquals(3L, ArrayUtil.max(1L, 3L));
        assertEquals(1L, ArrayUtil.min(3L, 1L));
        assertEquals(3.5, ArrayUtil.max(1.5, 3.5));
        assertEquals(1.5, ArrayUtil.min(3.5, 1.5));

        assertThrows(java.util.NoSuchElementException.class, ArrayUtil::max, "an empty array has no maximum");
        assertThrows(java.util.NoSuchElementException.class, () -> ArrayUtil.min(new int[0]));
    }
}
