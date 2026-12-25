package cn.coderule.common.util.lang.bean;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TypeUtilTest {

    static class StringList extends ArrayList<String> {
    }

    static class IntMap extends HashMap<String, Integer> {
    }

    static class Sample {
        public List<String> names(Map<String, Integer> in) {
            return null;
        }
    }

    @Test
    public void typeArgumentsOfASuperclass() {
        assertEquals(String.class, TypeUtil.getTypeArgument(StringList.class));
        assertArrayEquals(new Type[] {String.class}, TypeUtil.getTypeArguments(StringList.class));

        assertEquals(String.class, TypeUtil.getTypeArgument(IntMap.class, 0));
        assertEquals(Integer.class, TypeUtil.getTypeArgument(IntMap.class, 1));
    }

    @Test
    public void rawClassOfAType() {
        assertEquals(String.class, TypeUtil.getClass(String.class));
        assertEquals(StringList.class, TypeUtil.getClass(StringList.class));
    }

    @Test
    public void returnAndParameterTypesOfAMethod() throws Exception {
        Method method = Sample.class.getMethod("names", Map.class);

        assertEquals(List.class, TypeUtil.getClass(TypeUtil.getReturnType(method)));
        assertEquals(Map.class, TypeUtil.getClass(TypeUtil.getParamType(method, 0)));
    }
}
