package cn.coderule.common.collection.map;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StringMapTest {

    @Test
    public void test_of_builds_map_from_kv_pairs() {
        StringMap map = StringMap.of(
                "k1", "v1",
                "k2", "v2"
        );

        assertEquals(2, map.size(), "StringMap.of should hold all pairs");
        assertEquals("v1", map.get("k1"), "StringMap.of should map k1");
        assertEquals("v2", map.get("k2"), "StringMap.of should map k2");
    }

    @Test
    public void test_of_returns_new_empty_instance() {
        StringMap empty = StringMap.of();

        assertTrue(empty.isEmpty(), "StringMap.of() should be empty");
        assertEquals(0, empty.size(), "empty StringMap should have no entries");
    }

    @Test
    public void test_of_returns_independent_instances() {
        StringMap first = StringMap.of();
        StringMap second = StringMap.of((String[]) null);

        first.put("k1", "v1");

        assertTrue(second.isEmpty(), "each of() call should return an independent instance");
        assertEquals("v1", first.get("k1"));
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
    public void test_constructor_copies_given_map() {
        Map<String, String> source = new HashMap<>();
        source.put("k1", "v1");

        StringMap map = new StringMap(source);

        assertEquals("v1", map.get("k1"), "constructor should copy the source content");
    }

    @Test
    public void test_constructor_result_is_independent_from_source() {
        Map<String, String> source = new HashMap<>();
        source.put("k1", "v1");

        StringMap map = new StringMap(source);
        source.put("k2", "v2");
        map.put("k3", "v3");

        assertEquals(2, source.size(), "source should only contain its own changes");
        assertFalse(source.containsKey("k3"), "changes to the StringMap should not affect the source");
        assertFalse(map.containsKey("k2"), "changes to the source should not affect the StringMap");
        assertEquals("v1", map.get("k1"));
        assertEquals("v3", map.get("k3"));
    }

    @Test
    public void test_empty_instance_supports_put() {
        StringMap empty = StringMap.of();

        empty.put("k1", "v1");

        assertEquals("v1", empty.get("k1"), "empty StringMap is a regular HashMap and accepts puts");
    }
}
