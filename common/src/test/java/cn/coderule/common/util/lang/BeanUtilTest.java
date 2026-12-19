package cn.coderule.common.util.lang;

import cn.coderule.common.util.lang.bean.BeanUtil;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * com.wolf.common.util.lang
 *
 * @author Wingle
 * @since 2020/2/14 5:47 下午
 **/
public class BeanUtilTest {

    @Test
    @SuppressWarnings("all")
    public void testEquals() {
        assertTrue(BeanUtil.equals(Integer.valueOf(1), 1), "ObjectUtil.equals fail");
        assertTrue(BeanUtil.equals(Long.valueOf(1), 1L), "ObjectUtil.equals fail");
        assertTrue(BeanUtil.equals(Double.valueOf(1.0), 1.0), "ObjectUtil.equals fail");
    }

    @Test
    public void testEquals1() {
    }

    @Test
    public void inArray() {
    }

    @Test
    public void isEmpty() {
    }

    @Test
    public void testCopyProperties() {
    }

    @Test
    public void toMap() {
    }

    @Test
    public void toBean() {
    }

    @Test
    public void testEquals2() {
    }

    @Test
    public void newInstance() {
    }

    @Test
    public void isSimpleObject() {
    }

    @Test
    public void nullToBlank() {
    }

    @Test
    public void trim() {
    }

    @Test
    public void testToMap() {
        Map<String, Object> map = BeanUtil.toMap(DemoConst.class);

        assertEquals("G_PAY", map.get("GROUP_PAY"), "BeanUtil.toMap failed");
        assertEquals("PAYMENT", map.get("TOPIC_PAYMENT"), "BeanUtil.toMap failed");
    }

    @Test
    public void testToString() {
    }

    static class DemoConst {
        public static final String GROUP_PAY = "G_PAY";

        public static final String TOPIC_PAYMENT = "PAYMENT";
    }

    @Data
    static class Obj {
        private String name;
        private Integer age;
    }

    @Test
    public void commonsWrappers() {
        assertTrue(BeanUtil.getPropertyDescriptors(String.class).length > 0);
        assertNotNull(BeanUtil.getPropertyDescriptor(String.class, "class"));
        assertEquals(int.class, BeanUtil.findPropertyType("length", StringBuilder.class));

        assertTrue(BeanUtil.isSimpleProperty(String.class));
        assertTrue(BeanUtil.isSimpleValueType(Integer.class));
        assertFalse(BeanUtil.isSimpleValueType(java.util.HashMap.class));
    }

    @Test
    public void equalsIsObjectsEquals() {
        assertTrue(BeanUtil.equals(null, null));
        assertFalse(BeanUtil.equals(null, "a"));
        assertFalse(BeanUtil.equals("a", null));
        assertTrue(BeanUtil.equals("a", "a"));
        assertFalse(BeanUtil.equals("a", "b"));

        // identity wins even when equals says otherwise
        Object same = new Object() {
            @Override
            public boolean equals(Object o) {
                return false;
            }

            @Override
            public int hashCode() {
                return 1;
            }
        };
        assertTrue(BeanUtil.equals(same, same));
    }
}
