package cn.coderule.common.lang.type.map;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

@Getter
public class StringMap implements Serializable {
    private final static StringMap EMPTY = new StringMap(Map.of());

    private final Map<String, String> map;

    public static StringMap of(String... kvs) {
        if (kvs == null || kvs.length == 0) {
            return EMPTY;
        }

        if (kvs.length % 2 != 0) {
            throw new IllegalArgumentException("kvs must be even");
        }

        StringMap labels = new StringMap();
        for (int i = 0; i < kvs.length; i += 2) {
            labels.put(
                kvs[i],
                kvs[i + 1]
            );
        }

        return labels;
    }

    public StringMap() {
        this.map = new HashMap<>();
    }

    public StringMap(Map<String, String> map) {
        this.map = map;
    }

    public void put(String key, String value) {
        map.put(key, value);
    }

    public String get(String key) {
        return map.get(key);
    }

}
