package cn.coderule.common.collection.map;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class StringMap extends HashMap<String, String> implements Serializable {
    public static StringMap of(String... kvs) {
        StringMap map = new StringMap();
        map.putPairs(kvs);

        return map;
    }

    public StringMap() {
    }

    public StringMap(Map<String, String> map) {
        this.putAll(map);
    }

    public void putPairs(String... kvs) {
        if (kvs == null || kvs.length == 0) {
            return;
        }

        if (kvs.length % 2 != 0) {
            throw new IllegalArgumentException("kvs must be even");
        }

        for (int i = 0; i < kvs.length; i += 2) {
            put(
                kvs[i],
                kvs[i + 1]
            );
        }
    }

}
