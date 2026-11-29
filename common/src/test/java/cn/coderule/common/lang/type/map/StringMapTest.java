package cn.coderule.common.lang.type.map;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StringMapTest {

    @Test
    public void test_of_builds_map_from_kv_pairs() {
        StringMap map = StringMap.of(
                "k1", "v1",
                "k2", "v2"
        );

        assertEquals(2, map.getMap().size(), "StringMap.of should hold all pairs");
        assertEquals("v1", map.get("k1"), "StringMap.of should map k1");
        assertEquals("v2", map.get("k2"), "StringMap.of should map k2");
    }

    @Test
    public void test_of_returns_shared_empty_instance() {
        StringMap empty = StringMap.of();

        assertSame(empty, StringMap.of(), "StringMap.of() should reuse the shared empty instance");
        assertSame(empty, StringMap.of((String[]) null), "StringMap.of(null) should reuse the shared empty instance");
        assertTrue(empty.getMap().isEmpty(), "empty StringMap should be empty");
    }

    @Test
    public void test_of_throws_when_kv_count_is_odd() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> StringMap.of("k1", "v1", "k2")
        );

        assertEquals("kvs must be even", exception.getMessage());
    }

    @Test
    public void test_of_keeps_last_value_for_duplicate_keys() {
        StringMap map = StringMap.of(
                "k1", "v1",
                "k1", "v2"
        );

        assertEquals("v2", map.get("k1"), "later kv pair should override the earlier one");
    }

    @Test
    public void test_default_constructor_supports_put() {
        StringMap map = new StringMap();

        map.put("k1", "v1");

        assertEquals("v1", map.get("k1"), "put should add a new entry");
    }

    @Test
    public void test_put_overrides_existing_value() {
        StringMap map = new StringMap();
        map.put("k1", "v1");

        map.put("k1", "v2");

        assertEquals("v2", map.get("k1"), "put should override existing value");
    }

    @Test
    public void test_get_returns_null_for_missing_key() {
        StringMap map = new StringMap();

        assertNull(map.get("missing"), "get should return null for missing key");
    }

    @Test
    public void test_constructor_wraps_given_map() {
        Map<String, String> source = new HashMap<>();
        source.put("k1", "v1");

        StringMap map = new StringMap(source);

        assertSame(source, map.getMap(), "constructor should wrap the given map directly");
        assertEquals("v1", map.get("k1"), "wrapped map content should be visible");
    }

    @Test
    public void test_empty_instance_is_immutable() {
        StringMap empty = StringMap.of();

        assertThrows(
                UnsupportedOperationException.class,
                () -> empty.put("k1", "v1"),
                "EMPTY is backed by Map.of and is read-only"
        );
    }
}
