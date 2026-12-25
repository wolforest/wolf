package cn.coderule.common.util.lang.bean;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ReflectUtilTest {

    public static class Sample {
        private String name = "wolf";

        public String greet(String who) {
            return "hi " + who;
        }

        private int hidden() {
            return 42;
        }
    }

    @Test
    public void newInstancePicksTheConstructor() {
        Sample sample = ReflectUtil.newInstance(Sample.class);
        assertEquals("wolf", sample.name);

        assertEquals("abc", ReflectUtil.newInstance(StringBuilder.class, "abc").toString());
    }

    @Test
    public void fieldAccessReachesPrivateFields() {
        Sample sample = ReflectUtil.newInstance(Sample.class);

        assertEquals("wolf", ReflectUtil.getFieldValue(sample, "name"));
        ReflectUtil.setFieldValue(sample, "name", "pangu");
        assertEquals("pangu", sample.name);

        assertNotNull(ReflectUtil.getField(Sample.class, "name"));
        assertNull(ReflectUtil.getField(Sample.class, "nope"));
        assertTrue(ReflectUtil.getFields(Sample.class).length >= 1);
    }

    @Test
    public void methodLookupAndInvocation() {
        Sample sample = ReflectUtil.newInstance(Sample.class);

        Method greet = ReflectUtil.getMethod(Sample.class, "greet", String.class);
        assertNotNull(greet);
        assertTrue(ReflectUtil.getMethods(Sample.class).length > 0);

        assertEquals("hi wolf", ReflectUtil.invoke(sample, "greet", "wolf"));
        assertEquals(42, ReflectUtil.invoke(sample, "hidden"), "a private method is invocable");
    }
}
