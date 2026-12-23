package cn.coderule.common.util.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

public class ForyUtilTest {

    @Test
    public void serializeAndDeserializePojo() {
        Item item = new Item(1, "apple", List.of("fruit", "red"), Map.of("price", 12));

        byte[] data = ForyUtil.serialize(item);
        Item result = ForyUtil.deserialize(data);

        assertItemEquals(item, result);
    }

    @Test
    public void deserializeWithClass() {
        Item item = new Item(2, "banana", List.of("fruit"), Map.of("price", 5));

        byte[] data = ForyUtil.serialize(item);
        Item result = ForyUtil.deserialize(data, Item.class);

        assertItemEquals(item, result);
    }

    @Test
    public void deserializeListKeepsElementTypes() {
        List<Item> items = new ArrayList<>();
        items.add(new Item(1, "apple", List.of("fruit", "red"), Map.of("price", 12)));
        items.add(new Item(2, "banana", List.of("fruit"), Map.of("price", 5)));

        byte[] data = ForyUtil.serialize(items);
        List<Item> result = ForyUtil.deserialize(data);

        assertEquals(2, result.size());
        assertItemEquals(items.get(0), result.get(0));
        assertItemEquals(items.get(1), result.get(1));
    }

    @Test
    public void nullIsPassedThrough() {
        assertNull(ForyUtil.serialize(null));
        assertNull(ForyUtil.deserialize(null));
        assertNull(ForyUtil.deserialize(null, Item.class));
        assertNull(ForyUtil.copy(null));
    }

    @Test
    public void deserializeWithNullClassIsRejected() {
        byte[] data = ForyUtil.serialize(new Item(1, "apple", List.of(), Map.of()));

        assertThrows(NullPointerException.class, () -> ForyUtil.deserialize(data, null));
    }

    @Test
    public void copyCreatesDeepCopy() {
        Item item = new Item(1, "apple", new ArrayList<>(List.of("fruit")), new HashMap<>(Map.of("price", 12)));

        Item copy = ForyUtil.copy(item);

        assertNotSame(item, copy);
        assertItemEquals(item, copy);
        item.getTags().add("red");
        assertEquals(1, copy.getTags().size(), "copy should not share mutable state with the original");
    }

    @Test
    public void serializeWorksFromMultipleThreads() throws Exception {
        int threads = 4;
        int iterations = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int worker = 0; worker < threads; worker++) {
                int workerId = worker;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < iterations; i++) {
                        Item item = new Item(i, "worker-" + workerId, List.of("tag-" + i), Map.of("worker", workerId));
                        Item result = ForyUtil.deserialize(ForyUtil.serialize(item), Item.class);
                        assertItemEquals(item, result);
                    }
                }));
            }

            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static void assertItemEquals(Item expected, Item actual) {
        assertEquals(expected.getId(), actual.getId());
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getTags(), actual.getTags());
        assertEquals(expected.getScores(), actual.getScores());
    }

    public static class Item {
        private int id;
        private String name;
        private List<String> tags;
        private Map<String, Integer> scores;

        public Item() {
        }

        public Item(int id, String name, List<String> tags, Map<String, Integer> scores) {
            this.id = id;
            this.name = name;
            this.tags = tags;
            this.scores = scores;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }

        public Map<String, Integer> getScores() {
            return scores;
        }

        public void setScores(Map<String, Integer> scores) {
            this.scores = scores;
        }
    }
}
