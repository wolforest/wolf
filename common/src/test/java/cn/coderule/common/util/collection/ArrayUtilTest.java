package cn.coderule.common.util.collection;

import cn.coderule.common.util.lang.collection.ArrayUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
