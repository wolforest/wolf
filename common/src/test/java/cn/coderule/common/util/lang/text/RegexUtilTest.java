package cn.coderule.common.util.lang.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

public class RegexUtilTest {

    @Test
    public void isMatchIsAFullMatchAndContainsIsPartial() {
        assertTrue(RegexUtil.isMatch("\\d+", "123"));
        assertFalse(RegexUtil.isMatch("\\d+", "ab12c"), "a full match is required");
        assertTrue(RegexUtil.contains("\\d+", "ab12c"));
        assertFalse(RegexUtil.contains("\\d+", "abc"));
    }

    @Test
    public void groupsComeBackFromTheFirstAndEveryMatch() {
        assertEquals("a", RegexUtil.getGroup1("(\\w+)@(\\w+\\.com)", "mail a@x.com"), "group 1 is the first capturing group");

        assertEquals(List.of("a", "b"),
            RegexUtil.findAllGroup1("(\\w+)@(\\w+\\.com)", "mail a@x.com and b@y.com"));

        assertNull(RegexUtil.getGroup1("(\\w+)@(\\w+\\.com)", "no mail here"));
    }

    @Test
    public void countAndEscape() {
        assertEquals(3, RegexUtil.count("a", "banana"));
        assertEquals(0, RegexUtil.count("z", "banana"));

        String escaped = RegexUtil.escape("a.b*c");
        assertTrue(RegexUtil.isMatch(escaped, "a.b*c"), "the escaped pattern matches the literal text");
        assertFalse(RegexUtil.contains(escaped, "aXb"));
    }
}
