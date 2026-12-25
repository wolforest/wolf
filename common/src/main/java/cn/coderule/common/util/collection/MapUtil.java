package cn.coderule.common.util.collection;

import cn.coderule.common.util.lang.text.StringUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONWriter;
import com.google.common.collect.Maps;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * com.wolf.common.util.collection
 *
 * @author Wingle
 * @since 2020/2/17 5:55 下午
 **/
public class MapUtil {

    public static <K, V> HashMap<K, V> newHashMapWithExpectedSize(int expectedSize) {
        return Maps.newHashMapWithExpectedSize(expectedSize);
    }

    public static <K, V> Map<K, V> empty() {
        return Maps.newHashMap();
    }

    public static <K, V> boolean notEmpty(Map<K, V> map) {
        return notEmpty(map, false);
    }

    public static <K, V> boolean notEmpty(Map<K, V> map, boolean filterNulls) {
        if (map == null) {
            return false;
        }

        if (map.isEmpty()) {
            return false;
        }

        if (!filterNulls) {
            return true;
        }

        for (Map.Entry<K, V> entry : map.entrySet()) {
            if (null != entry.getKey() && null != entry.getValue()) {
                return true;
            }
        }

        return false;
    }

    public static <K, V> boolean isEmpty(Map<K, V> map, boolean filterNulls) {
        return ! notEmpty(map, filterNulls);
    }

    public static <K, V> boolean isEmpty(Map<K, V> map) {
        return ! notEmpty(map);
    }

    public static int calculateLength(Map<String, String> map) {
        return calculateLength(map, StandardCharsets.UTF_8);
    }

    public static int calculateLength(Map<String, String> map, Charset charset) {
        if (isEmpty(map)) {
            return 0;
        }

        int size = 0;
        for (Map.Entry<String, String> entry : map.entrySet()) {
            size += entry.getKey().getBytes(charset).length;
            size += entry.getValue().getBytes(charset).length;
        }

        return size;
    }

    public static <K, V> List<V> toList(Map<K, V> map) {
        if (isEmpty(map)) {
            return ListUtil.empty();
        }

        return new ArrayList<>(map.values());
    }

    public static <K, V> boolean containsNull(@NonNull Map<K, V> map) {
        return map.containsKey(null) || map.containsValue(null);
    }

    public static <K, V> Map<K, V> subMap(Map<K, V> map, Collection<K> keys) {
        return subMap(map, keys, false);
    }

    public static <K, V> Map<K, V> subMap(Map<K, V> map, Collection<K> keys, boolean skipNulls) {
        if (CollectionUtil.isEmpty(keys)) {
            return empty();
        }

        Map<K, V> result = new HashMap<>();
        V v;
        for (K k : keys) {
            v = map.get(k);

            if (null == v && skipNulls) {
                continue;
            }

            result.put(k, v);
        }

        return result;
    }

    public static <K, V> Map<K, V> exceptKeys(Map<K, V> map, List<K> keys) {
        if (isEmpty(map)) {
            return empty();
        }

        return map.entrySet()
                .stream()
                .filter(e -> !keys.contains(e.getKey()))
                .collect(HashMap::new, (newMap, entry) -> newMap.put(entry.getKey(), entry.getValue()), HashMap::putAll);
    }

    public static <K, V> Map<K, V> replaceValues(Map<K, V> map, List<K> keys, V replace) {
        if (isEmpty(map)) {
            return empty();
        }

        return map.entrySet()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, p -> keys.contains(p.getKey()) ? replace : p.getValue()));
    }

    public static <K, V> Map<K, V> filterNull(Map<K, V> map) {
        if (isEmpty(map)) {
            return empty();
        }

        return map.entrySet()
                .stream()
                .filter(e -> null != e.getValue())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public static <K, V> Map<K, V> filterBlank(Map<K, V> map) {
        if (isEmpty(map)) {
            return empty();
        }

        return map.entrySet()
                .stream()
                .filter(e -> {
                    V val = e.getValue();
                    if (val instanceof String) {
                        return !StringUtil.isBlank(val);
                    } else {
                        return null != val;
                    }
                })
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @SafeVarargs
    public static <K, V> Map<K, V> subMap(Map<K, V> map, boolean skipNulls, K... keys) {
        return subMap(map, Arrays.asList(keys), skipNulls);
    }

    @SafeVarargs
    public static <K, V> Map<K, V> subMap(Map<K, V> map, K... keys) {
        return subMap(map, Arrays.asList(keys));
    }

    public static <K, V> void remove(Map<K, V> map, Collection<K> keys) {
        if (CollectionUtil.isEmpty(keys)) {
            return ;
        }

        for (K k : keys) {
            map.remove(k);
        }
    }

    @SafeVarargs
    public static <K, V> void remove(Map<K, V> map, K... keys) {
        remove(map, Arrays.asList(keys));
    }

    public static <K, V> boolean contains(@NonNull Map<K, V>map, Collection<K> keys) {
        if (CollectionUtil.isEmpty(keys)) {
            return false;
        }

        for (K k : keys) {
            if (null == map.get(k)) {
                return false;
            }
        }

        return true;
    }

    @SafeVarargs
    public static <K, V> boolean contains(@NonNull Map<K, V>map, K... keys) {
        return contains(map, Arrays.asList(keys));
    }

    public static <K, V> Map<K, V> difference(Map<K, V> left, Map<K, V> right) {
        return Maps.difference(left, right).entriesOnlyOnLeft();
    }

    public static <K, V> Map<K, V> merge(@NonNull Map<K, V> map1, @NonNull Map<K, V> map2) {
        return Stream.of(map1, map2)
            .flatMap(map -> map.entrySet().stream())
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                Map.Entry::getValue,
                (v1, v2) -> v2
            ));
    }

    // ---------- fastjson2 thin wrapper: JSON ----------
    /**
     * 深拷贝：嵌套的 Map / 集合 / 数组 / bean 一并复制并保留原类型，Map 保留具体实现类，值为 null 的 entry 原样保留。
     * source 为 null 时返回 null；无法实例化的 Map(如 Map.of)、没有默认构造器的 bean、循环引用会抛异常。
     */
    public static <K, V> Map<K, V> deepCopy(Map<K, V> source) {
        return JSON.copy(source, JSONWriter.Feature.WriteMapNullValue);
    }

    // ---------- hutool thin wrappers: cn.hutool.core.map.MapUtil (typed lookup, lenient) ----------
    /**
     * Lenient typed lookup: "1,234" → 1234, 12.9 → 12, true → 1, "" → null; an unparseable
     * value like "abc" throws NumberFormatException.
     */
    public static String getStr(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getStr(map, key);
    }

    public static String getStr(Map<?, ?> map, Object key, String defaultValue) {
        return cn.hutool.core.map.MapUtil.getStr(map, key, defaultValue);
    }

    public static Integer getInt(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getInt(map, key);
    }

    public static Integer getInt(Map<?, ?> map, Object key, Integer defaultValue) {
        return cn.hutool.core.map.MapUtil.getInt(map, key, defaultValue);
    }

    public static Long getLong(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getLong(map, key);
    }

    public static Long getLong(Map<?, ?> map, Object key, Long defaultValue) {
        return cn.hutool.core.map.MapUtil.getLong(map, key, defaultValue);
    }

    public static Double getDouble(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getDouble(map, key);
    }

    public static Double getDouble(Map<?, ?> map, Object key, Double defaultValue) {
        return cn.hutool.core.map.MapUtil.getDouble(map, key, defaultValue);
    }

    public static Float getFloat(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getFloat(map, key);
    }

    public static Float getFloat(Map<?, ?> map, Object key, Float defaultValue) {
        return cn.hutool.core.map.MapUtil.getFloat(map, key, defaultValue);
    }

    public static Boolean getBool(Map<?, ?> map, Object key) {
        return cn.hutool.core.map.MapUtil.getBool(map, key);
    }

    public static Boolean getBool(Map<?, ?> map, Object key, Boolean defaultValue) {
        return cn.hutool.core.map.MapUtil.getBool(map, key, defaultValue);
    }

    /** converts the value through Convert, same leniency as the typed getters above */
    public static <T> T get(Map<?, ?> map, Object key, Class<T> targetClass) {
        return cn.hutool.core.map.MapUtil.get(map, key, targetClass);
    }

    public static <T> T get(Map<?, ?> map, Object key, Class<T> targetClass, T defaultValue) {
        return cn.hutool.core.map.MapUtil.get(map, key, targetClass, defaultValue);
    }

    /** renames the key in place and returns the same map; IllegalArgumentException when newKey already exists */
    public static <K, V> Map<K, V> renameKey(Map<K, V> map, K oldKey, K newKey) {
        return cn.hutool.core.map.MapUtil.renameKey(map, oldKey, newKey);
    }

    /** converts underscore keys to camelCase, a new map */
    public static <K, V> Map<K, V> toCamelCaseMap(Map<K, V> map) {
        return cn.hutool.core.map.MapUtil.toCamelCaseMap(map);
    }

    /** null keys and values are joined as "null" */
    public static <K, V> String join(Map<K, V> map, String entrySeparator, String keyValueSeparator) {
        return cn.hutool.core.map.MapUtil.join(map, entrySeparator, keyValueSeparator);
    }

    /** entries joined in key order, for signatures; otherParams are appended at the end, e.g. the signing secret */
    public static String sortJoin(Map<?, ?> map, String entrySeparator, String keyValueSeparator, String... otherParams) {
        return cn.hutool.core.map.MapUtil.sortJoin(map, entrySeparator, keyValueSeparator, false, otherParams);
    }
}
