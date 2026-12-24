package cn.coderule.common.util.collection;

import cn.coderule.common.util.collection.MapUtil;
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

    @Test
    public void typedGettersAreLenient() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", "12");
        map.put("b", " 12 ");
        map.put("c", "1,234");
        map.put("d", 12.9);
        map.put("e", true);
        map.put("f", "");
        map.put("g", "abc");

        assertEquals(12, MapUtil.getInt(map, "a"));
        assertEquals(12, MapUtil.getInt(map, "b"));
        assertEquals(1234, MapUtil.getInt(map, "c"), "thousand separators are accepted");
        assertEquals(12, MapUtil.getInt(map, "d"), "decimals truncate");
        assertEquals(1, MapUtil.getInt(map, "e"), "true becomes 1");
        assertNull(MapUtil.getInt(map, "f"), "an empty value is null");
        assertThrows(NumberFormatException.class, () -> MapUtil.getInt(map, "g"), "garbage fails loudly");

        assertEquals("12.9", MapUtil.getStr(map, "d"), "the value's own string form, no truncation");
        assertEquals(12L, MapUtil.getLong(map, "a"));
        assertEquals(12.9, MapUtil.getDouble(map, "d"));
        assertEquals(true, MapUtil.getBool(map, "e"));
        assertEquals(-1, MapUtil.getInt(map, "missing", -1));
        assertNull(MapUtil.getInt(null, "a"));
    }

    @Test
    public void typedGetWithAClass() {
        Map<String, Object> map = new HashMap<>();
        map.put("port", "8080");

        assertEquals(8080, MapUtil.get(map, "port", Integer.class));
        assertEquals(8080L, MapUtil.get(map, "port", Long.class));
        assertEquals(-1, MapUtil.get(map, "missing", Integer.class, -1));
    }

    @Test
    public void renameKeyRenamesInPlaceAndCamelCaseKeys() {
        Map<String, Integer> map = new HashMap<>();
        map.put("old", 1);

        Map<String, Integer> renamed = MapUtil.renameKey(map, "old", "new");

        assertSame(map, renamed, "the rename happens in place, the same map comes back");
        assertEquals(1, renamed.get("new"));
        assertFalse(renamed.containsKey("old"));
        assertThrows(IllegalArgumentException.class, () -> MapUtil.renameKey(map, "new", "new"),
            "renaming onto an existing key fails");

        Map<String, Integer> snake = new HashMap<>();
        snake.put("server_port", 8080);
        assertTrue(MapUtil.toCamelCaseMap(snake).containsKey("serverPort"));
    }

    @Test
    public void joinAndSortJoin() {
        Map<String, Integer> map = new java.util.LinkedHashMap<>();
        map.put("b", 2);
        map.put("a", 1);

        assertEquals("b=2&a=1", MapUtil.join(map, "&", "="), "entry order is the map order");

        assertEquals("a=1&b=2", MapUtil.sortJoin(map, "&", "="), "sorted by key");
        assertEquals("a=1&b=2secret", MapUtil.sortJoin(map, "&", "=", "secret"), "otherParams are appended at the end");
    }
}
