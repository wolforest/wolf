package cn.coderule.common.util.collection;

import cn.coderule.common.util.lang.collection.MapUtil;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * com.wolf.common.util.collection
 *
 * @author Wingle
 * @since 2020/2/18 8:24 上午
 **/
public class MapUtilTest {

    @Test
    public void empty() {

    }

    @Test
    public void hasValue() {
    }

    @Test
    public void testHasValue() {
    }

    @Test
    public void isEmpty() {
        assertTrue(MapUtil.isEmpty(null), "null isEmpty failed");
        assertTrue(MapUtil.isEmpty(MapUtil.empty()), "emptyMap isEmpty failed");

        Map<String, Object> map = new HashMap<>();
        assertTrue(MapUtil.isEmpty(map), "emptyMap isEmpty failed");

        map.put(null, "nullValue");
        assertTrue(MapUtil.isEmpty(map, true), "null key isEmpty failed");

        map.put("nullKey", null);
        assertTrue(MapUtil.isEmpty(map, true), "null value isEmpty failed");

        map.put("a", "abc");
        assertFalse(MapUtil.isEmpty(map, true), "map notEmpty failed");
    }

    @Test
    public void containsNull() {
        Map<String, Object> map = new HashMap<>();
        assertFalse(MapUtil.containsNull(map), "containsNull failed");

        map.put("nullKey", null);
        assertTrue(MapUtil.containsNull(map), "containsNull failed");

        map.put(null, "nullValue");
        assertTrue(MapUtil.containsNull(map), "containsNull failed");
    }

    @Test
    public void containsNullValue() {
        Map<String, Object> map = new HashMap<>();
        map.put("nullKey", null);

        assertTrue(map.containsValue(null), "containsNullValue failed");
    }

    @Test
    public void containsNullKey() {
        Map<String, Object> map = new HashMap<>();
        map.put(null, "nullValue");

        assertTrue(map.containsKey(null), "containsNullKey failed");
    }

    @Test
    public void subMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        Map<String, Object> sub = MapUtil.subMap(map, "a", "b", "e");

        assertNotNull(sub, "subMap failed");
        assertEquals(1, sub.get("a"), "subMap failed");
        assertTrue(sub.containsKey("e"), "subMap failed");
        assertNull(sub.get("e"), "subMap failed");
    }

    @Test
    public void subMapNullKeys() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        Map<String, Object> sub = MapUtil.subMap(map);

        assertNotNull(sub, "subMap failed");
        assertTrue(sub.isEmpty(), "subMap failed");
    }

    @Test
    public void testSubMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        Map<String, Object> sub = MapUtil.subMap(map, true, "a", "b", "e");

        assertNotNull(sub, "subMap failed");
        assertEquals(1, sub.get("a"), "subMap failed");
        assertFalse(sub.containsKey("e"), "subMap skipNulls failed");
        assertNull(sub.get("e"), "subMap failed");
    }

    @Test
    public void testSubMap1() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        String[] keys = new String[]{"a", "b", "e"};
        List<String> keyList = Arrays.asList(keys);

        Map<String, Object> sub = MapUtil.subMap(map, keyList);

        assertNotNull(sub, "subMap failed");
        assertEquals(1, sub.get("a"), "subMap failed");
        assertTrue(sub.containsKey("e"), "subMap failed");
        assertNull(sub.get("e"), "subMap failed");
    }

    @Test
    public void testSubMap2() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        String[] keys = new String[]{"a", "b", "e"};
        List<String> keyList = Arrays.asList(keys);

        Map<String, Object> sub = MapUtil.subMap(map, keyList, true);


        assertNotNull(sub, "subMap failed");
        assertEquals(1, sub.get("a"), "subMap failed");
        assertFalse(sub.containsKey("e"), "subMap skipNulls failed");
        assertNull(sub.get("e"), "subMap failed");
    }

    @Test
    public void remove() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        String[] keys = new String[]{"a", "b", "e"};
        List<String> keyList = Arrays.asList(keys);

        MapUtil.remove(map, keyList);
        assertFalse(map.containsKey("a"), "MapUtil.remove failed");
        assertFalse(map.containsKey("b"), "MapUtil.remove failed");
        assertFalse(map.containsKey("e"), "MapUtil.remove failed");
    }

    @Test
    public void testRemove() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        MapUtil.remove(map, "a", "b", "e");
        assertFalse(map.containsKey("a"), "MapUtil.remove failed");
        assertFalse(map.containsKey("b"), "MapUtil.remove failed");
        assertFalse(map.containsKey("e"), "MapUtil.remove failed");
    }

    @Test
    public void contains() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", 2);
        map.put("c", 3);
        map.put("d", 4);
        map.put("e", null);

        String[] key1 = new String[]{"a", "b", "e"};
        List<String> keyList1 = Arrays.asList(key1);
        assertFalse(MapUtil.contains(map, key1), "MapUtil.contains failed");
        assertFalse(MapUtil.contains(map, keyList1), "MapUtil.contains failed");

        String[] key2 = new String[]{"a", "b"};
        List<String> keyList2 = Arrays.asList(key2);
        assertTrue(MapUtil.contains(map, key2), "MapUtil.contains failed");
        assertTrue(MapUtil.contains(map, keyList2), "MapUtil.contains failed");


        assertTrue(MapUtil.contains(map, "a", "b", "c"), "MapUtil.contains failed");
        assertFalse(MapUtil.contains(map, "a", "b", "f"), "MapUtil.contains failed");
        assertFalse(MapUtil.contains(map, "n", "h", "f"), "MapUtil.contains failed");
    }

    private Map<String, Object> createTree(int no, int max, boolean isStatus) {
        Map<String, Object> tree = new HashMap<>();

        if (isStatus) {
            tree.put("enable", false);
        } else {
            tree.put("enable", true);
            tree.put("name", "name:" + no);
            tree.put("age", no);
        }

        if (no < max) {
            tree.put("children", createTree(++no, max, isStatus));
        }

        return tree;
    }

    @Test
    @SuppressWarnings({"unchecked"})
    public void deepCopy() {
        Map<String, Object> inner = new HashMap<>();
        inner.put("enable", true);

        Map<String, Object> source = new LinkedHashMap<>();
        source.put("inner", inner);
        source.put("list", new ArrayList<>(List.of("a")));
        source.put("nil", null);

        Map<String, Object> copy = MapUtil.deepCopy(source);

        assertEquals(source, copy, "MapUtil.deepCopy failed");
        assertEquals(LinkedHashMap.class, copy.getClass(), "MapUtil.deepCopy failed");

        ((Map<String, Object>) copy.get("inner")).put("enable", false);
        ((List<String>) copy.get("list")).add("b");
        copy.put("extra", 1);

        assertEquals(Boolean.TRUE, inner.get("enable"), "MapUtil.deepCopy failed");
        assertEquals(List.of("a"), source.get("list"), "MapUtil.deepCopy failed");
        assertFalse(source.containsKey("extra"), "MapUtil.deepCopy failed");
        assertNull(MapUtil.deepCopy(null), "MapUtil.deepCopy failed");
    }

    private Map<String, Channel> createChannelMap(int num) {
        Map<String, Channel> map = new HashMap<>();

        String k; Channel v;
        for (int i = 0; i < num; i++) {
            k = "k:" + i;

            v = new Channel();
            v.setEnable(true);
            v.setName(k);

            map.put(k, v);
        }

        return map;
    }

    private Map<String, Channel> createSwitchMap(int num) {
        Map<String, Channel> map = new HashMap<>();

        String k; Channel v;
        for (int i = 0; i < num; i++) {
            k = "k:" + i;

            v = new Channel();
            v.setEnable(i % 2 == 0);

            map.put(k, v);
        }

        return map;
    }

    @Data
    static class Channel {
        private boolean enable;
        private String name;
    }

    @Test
    public void emptyMapIsMutable() {
        Map<String, String> map = MapUtil.empty();

        assertTrue(map.isEmpty());
        map.put("a", "b");
        assertEquals("b", map.get("a"));
    }
}
