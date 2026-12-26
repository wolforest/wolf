package cn.coderule.common.lang.string;

import cn.coderule.common.lang.type.text.WordDistance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Wingle
 * @since 2021/9/16 下午5:09
 **/
public class WordDistanceTest {

    @Test
    public void calculate_delete() {
        String first = "mouse";
        String second = "mouuse";
        int distance = WordDistance.get(first, second);

        assertEquals(1, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_1() {
        String first = "add";
        String second = "add1";
        int distance = WordDistance.get(first, second);

        assertEquals(1, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_2() {
        String first = "add";
        String second = "acd";
        int distance = WordDistance.get(first, second);

        assertEquals(1, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_3() {
        String first = "add";
        String second = "add";
        int distance = WordDistance.get(first, second);

        assertEquals(0, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_4() {
        String first = "add";
        String second = "acc";
        int distance = WordDistance.get(first, second);

        assertEquals(2, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_5() {
        String first = "ad";
        String second = "ac";
        int distance = WordDistance.get(first, second);

        assertEquals(1, distance, "WordDistance calculate fail");
    }

    @Test
    public void calculate_null() {
        assertEquals(-1, WordDistance.get(null, "add"), "WordDistance calculate fail");
        assertEquals(-1, WordDistance.get("add", null), "WordDistance calculate fail");
    }

    @Test
    public void calculate_empty() {
        assertEquals(0, WordDistance.get("", ""), "WordDistance calculate fail");
        assertEquals(3, WordDistance.get("", "add"), "WordDistance calculate fail");
        assertEquals(3, WordDistance.get("add", ""), "WordDistance calculate fail");
    }

    @Test
    public void calculate_symmetric() {
        assertEquals(WordDistance.get("kitten", "sitting"), WordDistance.get("sitting", "kitten"), "WordDistance calculate fail");
        assertEquals(3, WordDistance.get("kitten", "sitting"), "WordDistance calculate fail");
    }

}
