package cn.coderule.common.util.collection;

import cn.coderule.common.util.lang.collection.ListUtil;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * com.wolf.common.util.collection
 *
 * @author Wingle
 * @since 2020/3/7 6:05 下午
 **/
public class ListUtilTest {

    @Test
    public void empty() {
    }

    @Test
    public void notEmpty() {
    }

    @Test
    public void isEmpty() {
    }

    @Test
    public void last() {
    }

    @Test
    public void random() {
    }

    @Test
    public void testRandom() {
        List<Integer> list = Arrays.asList(1, 2, 3, 4, 5, 6);

        List<Integer> result = ListUtil.random(list, 2);

        assertEquals(2, result.size(), "ListUtil.random fail");
    }

    @Test
    public void emptyListIsMutable() {
        List<String> list = ListUtil.empty();

        assertTrue(list.isEmpty());
        list.add("a");
        assertEquals(1, list.size());
    }

    @Test
    public void inListEdgeCases() {
        assertTrue(ListUtil.inList("a", Arrays.asList("a", "b")));
        assertFalse(ListUtil.inList("c", Arrays.asList("a", "b")));
        assertFalse(ListUtil.inList("a", java.util.Collections.emptyList()));
        assertFalse(ListUtil.inList("a", java.util.List.of("b")));

        assertTrue(ListUtil.inList(null, Arrays.asList("a", null)));
        assertFalse(ListUtil.inList(null, java.util.List.of("a")));
        assertFalse(ListUtil.inList("a", Arrays.asList(null, "b")));

        assertThrows(NullPointerException.class, () -> ListUtil.inList("a", null));
    }
}
