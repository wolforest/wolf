package cn.coderule.common.util.lang.text;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * com.wolf.common.util
 *
 * @author Wingle
 * @since 2019/12/10 9:57 上午
 **/
public class StringUtilTest {

    @Test
    public void hasValue() {
        assertTrue(StringUtil.notEmpty(" "), "space hasValue");
        assertFalse(StringUtil.notEmpty(null), "null do not hasValue");
        assertFalse(StringUtil.notEmpty(""), "empty string do not hasValue");
        assertTrue(StringUtil.notEmpty("abc"), "common string hasValue");
    }

    @Test
    public void joinWith() {
        String s;

        s = StringUtil.joinWith(" ", "f", "", "t");
        assertEquals(s, "f  t", "StringUtil.join fail");

        s = StringUtil.joinSkipBlank(" ", "f", "", "t");
        assertEquals(s, "f t", "StringUtil.join fail");
    }

    @Test
    public void isTrue() {
    }

    @Test
    public void isFalse() {
    }

    @Test
    public void containsSpace() {
    }

    @Test
    public void ltrim() {
        String a = "abcdef";
        String prefix = "abc";

        a = StringUtil.ltrim(a, prefix);
        String expected = "def";

        assertEquals(expected, a, "StringUtil.ltrim fail");
    }

    @Test
    public void rtrim() {
        String a = "abcdef";
        String suffix = "def";
        String expected = "abc";

        a = StringUtil.rtrim(a, suffix);
        assertEquals(expected, a, "StringUtil.rtrim fail");

    }

    @Test
    public void rtrim_long_string() {
        String a = "abcdefghijklmn";
        String suffix = "lmn";
        String expected = "abcdefghijk";

        a = StringUtil.rtrim(a, suffix);
        assertEquals(expected, a, "StringUtil.rtrim fail");

    }

    @Test
    public void lowerCamel() {
        String s = "trade_order_name";
        String expect = "tradeOrderName";

        assertEquals(expect, StringUtil.lowerCamel(s), "StringUtil.lowerCamel fail");
        assertEquals(expect, StringUtil.camel(s), "StringUtil.lowerCamel fail");

        assertEquals(s, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");
        assertEquals(s, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");
    }

    @Test
    public void lowerCamel_dot() {
        String s1 = "trade.order.name";
        String s2 = "trade_order_name";
        String expect = "tradeOrderName";

        assertEquals(expect, StringUtil.lowerCamel(s1, "."), "StringUtil.lowerCamel fail");
        assertEquals(expect, StringUtil.camel(s1, "."), "StringUtil.lowerCamel fail");

        assertEquals(s2, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");
        assertEquals(s2, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");

        assertEquals(s1, StringUtil.camelTo(expect, "."), "StringUtil.lowerUnderscore fail");
        assertEquals(s1, StringUtil.camelTo(expect, "."), "StringUtil.lowerUnderscore fail");
    }

    @Test
    public void lowerCamel_minus() {
        String s1 = "trade-order-name";
        String s2 = "trade_order_name";
        String expect = "tradeOrderName";

        assertEquals(expect, StringUtil.lowerCamel(s1, "-"), "StringUtil.lowerCamel fail");
        assertEquals(expect, StringUtil.camel(s1, "-"), "StringUtil.lowerCamel fail");

        assertEquals(s2, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");
        assertEquals(s2, StringUtil.lowerUnderscore(expect), "StringUtil.lowerUnderscore fail");


        assertEquals(s1, StringUtil.camelTo(expect, "-"), "StringUtil.lowerUnderscore fail");
        assertEquals(s1, StringUtil.camelTo(expect, "-"), "StringUtil.lowerUnderscore fail");
    }

    @Test
    public void capitalize() {
        assertNull(StringUtil.capitalize(null), "capitalize fail");
        assertEquals("", StringUtil.capitalize(""), "capitalize fail");
        assertEquals(" ", StringUtil.capitalize(" "), "capitalize fail");

        assertEquals("Trade", StringUtil.capitalize("trade"), "capitalize fail");
        assertEquals("Trade", StringUtil.capitalize("Trade"), "capitalize fail");
        assertEquals("TRADE", StringUtil.capitalize("tRADE"), "capitalize fail");
    }

    @Test
    public void uncapitalize() {
        assertNull(StringUtil.uncapitalize(null), "capitalize fail");
        assertEquals("", StringUtil.uncapitalize(""), "capitalize fail");
        assertEquals(" ", StringUtil.uncapitalize(" "), "capitalize fail");

        assertEquals("trade", StringUtil.uncapitalize("trade"), "capitalize fail");
        assertEquals("trade", StringUtil.uncapitalize("Trade"), "capitalize fail");
        assertEquals("tRADE", StringUtil.uncapitalize("TRADE"), "capitalize fail");
    }

    @Test
    public void ucWords() {
        assertNull(StringUtil.ucWords(null), "capitalize fail");
        assertEquals("", StringUtil.ucWords(""), "capitalize fail");
        assertEquals(" ", StringUtil.ucWords(" "), "capitalize fail");

        assertEquals("Trade.Order.Line", StringUtil.ucWords("trade.order.line", "."), "capitalize fail");
        assertEquals("Trade.Order.Line", StringUtil.ucWords("Trade.Order.Line", "."), "capitalize fail");
        assertEquals("TRAde.Order.Line", StringUtil.ucWords("TRAde.Order.Line", "."), "capitalize fail");
    }

    @Test
    public void lcWords() {
        assertNull(StringUtil.lcWords(null), "capitalize fail");
        assertEquals("", StringUtil.lcWords(""), "capitalize fail");
        assertEquals(" ", StringUtil.lcWords(" "), "capitalize fail");

        assertEquals("trade.order.line", StringUtil.lcWords("Trade.Order.Line", "."), "capitalize fail");
        assertEquals("trade.order.line", StringUtil.lcWords("Trade.Order.Line", "."), "capitalize fail");
        assertEquals("tRAde.order.line", StringUtil.lcWords("TRAde.Order.Line", "."), "capitalize fail");
    }

    @Test
    public void split() {
        String s;

        s = "hello";
        String[] sArr1 = StringUtil.split(s, "-");
        assertEquals(1, sArr1.length, "StringUtil.split fail");
        assertEquals(s, sArr1[0], "StringUtil.split fail");

        s = "hello-world";
        String[] sArr2 = StringUtil.split(s, "-");
        assertEquals(2, sArr2.length, "StringUtil.split fail");
        assertEquals("hello", sArr2[0], "StringUtil.split fail");
        assertEquals("world", sArr2[1], "StringUtil.split fail");

        s = "h/e/l/l/o";
        String[] sArr3 = s.split("/", 2);
        assertEquals(2, sArr3.length, "StringUtil.split fail");
        assertEquals("h", sArr3[0], "StringUtil.split fail");
        assertEquals("e/l/l/o", sArr3[1], "StringUtil.split fail");

        s = "hello";
        String[] sArr4 = s.split("/", 2);
        assertEquals(1, sArr4.length, "StringUtil.split fail");
        assertEquals("hello", sArr4[0], "StringUtil.split fail");
    }

    @Test
    public void remove() {
        List<String> subs = Arrays.asList(" dLocal", " dokypay");
        String s = "I love dlocal DLocal dokypay Dokypay";
        String expected = "I love";

        assertEquals(expected, StringUtil.remove(s, subs), "StringUtil.remove fail");
    }

    @Test
    public void remove1() {
        List<String> subs = Arrays.asList("dLocal", "dokypay");
        String s = "I love dlocal DLocal dokypay Dokypay";
        String expected = "I love    ";

        assertEquals(expected, StringUtil.remove(s, subs), "StringUtil.remove fail");
    }

    @Test
    public void replace() {
        Map<String, String> map = new HashMap<>();
        map.put("dlocal", "dl");
        map.put("dokypay", "dk");
        map.put("PayTm", "tm");

        String s = "I love dlocal DLocal dokypay Dokypay";
        String expected = "I love dl dl dk dk";
        assertEquals(expected, StringUtil.replace(s, map), "StringUtil.replace fail");
    }

    @Test
    public void substringLastTo() {
        String s, expected, sep;

        s = "abc";
        sep = ":";
        expected = "";
        assertEquals(expected, StringUtil.substringLastTo(s, sep), "StringUtil.substringTo fail");

        s = "abc";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringLastTo(s, sep, true), "StringUtil.substringTo fail");

        s = "abc:d";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringLastTo(s, sep), "StringUtil.substringTo fail");

        s = "abc:d:e";
        sep = ":";
        expected = "abc:d";
        assertEquals(expected, StringUtil.substringLastTo(s, sep), "StringUtil.substringTo fail");
    }

    @Test
    public void substringLastFrom() {
        String s, expected, sep;

        s = "abc";
        sep = ":";
        expected = "";
        assertEquals(expected, StringUtil.substringLastFrom(s, sep), "StringUtil.substringFrom fail");

        s = "abc";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringLastFrom(s, sep, true), "StringUtil.substringFrom fail");

        s = "abc:d";
        sep = ":";
        expected = "d";
        assertEquals(expected, StringUtil.substringLastFrom(s, sep), "StringUtil.substringFrom fail");

        s = "abc:d:e";
        sep = ":";
        expected = "e";
        assertEquals(expected, StringUtil.substringLastFrom(s, sep), "StringUtil.substringFrom fail");
    }

    @Test
    public void substringTo() {
        String s, expected, sep;

        s = "abc";
        sep = ":";
        expected = "";
        assertEquals(expected, StringUtil.substringTo(s, sep), "StringUtil.substringTo fail");

        s = "abc";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringTo(s, sep, true), "StringUtil.substringTo fail");

        s = "abc:d";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringTo(s, sep), "StringUtil.substringTo fail");
    }

    @Test
    public void substringFrom() {
        String s, expected, sep;

        s = "abc";
        sep = ":";
        expected = "";
        assertEquals(expected, StringUtil.substringFrom(s, sep), "StringUtil.substringFrom fail");

        s = "abc";
        sep = ":";
        expected = "abc";
        assertEquals(expected, StringUtil.substringFrom(s, sep, true), "StringUtil.substringFrom fail");

        s = "abc:d";
        sep = ":";
        expected = "d";
        assertEquals(expected, StringUtil.substringFrom(s, sep), "StringUtil.substringFrom fail");

        //分隔符为2个字符的场景
        s="jdbc:mysql://127.0.0.1:3306";
        sep="//";
        expected = "127.0.0.1:3306";
        assertEquals(expected, StringUtil.substringFrom(s, sep), "StringUtil.substringFrom fail");

    }


    @Test
    public void substringToBlank() {
        String s = "Failed to invoke the method payout in the service com.wolf.business.pay.api.service.gateway.PayoutGatewayService. Tried 1 times of the providers [172.16.192.15:9080] (1/1) from the registry localhost:9090 on the consumer 47.111.7.95 using the dubbo version 2.7.3. Last error is: Invoke remote method timeout. method: payout, provider:";
        String expected = "Failed to invoke the method";

        String r2 = StringUtil.substringToBlank(s, 20);
        assertNotEquals(expected, r2, "StringUtil.substringToBlank fail");

        String r1 = StringUtil.substringToBlank(s, 22);
        assertEquals(expected, r1, "StringUtil.substringToBlank fail");

        String r3 = StringUtil.substringToBlank(s, 21);
        assertEquals(expected, r3, "StringUtil.substringToBlank fail");

        String r4 = StringUtil.substringToBlank(s, 23);
        assertEquals(expected, r4, "StringUtil.substringToBlank fail");
    }

    @Test
    public void startWith() {
        String s1 = " [";
        String s2 = " {";

        assertTrue(StringUtil.startsWith(s1, "[", true), "startWith fail");
        assertFalse(StringUtil.startsWith(s2, "[", true), "startWith fail");
    }

    @Test
    public void endsWith() {
        String s1 = "a_no ";
        String s2 = "b_id";

        assertTrue(StringUtil.endsWith(s1, "_no", true), "endsWith fail");
        assertTrue(StringUtil.endsWith(s2, "_id", true), "endsWith fail");
    }


    @Test
    public void isEmpty() {
    }

    @Test
    public void testIsEmpty() {
    }

    @Test
    public void notBlank() {
    }

    @Test
    public void isBlank() {
    }

    @Test
    public void testIsBlank() {
    }

    @Test
    public void testNotBlank() {
    }

    @Test
    public void notEmpty() {
    }

    @Test
    public void isZero() {
        assertFalse(StringUtil.isZero(null), "StringUtil.isZero failed");
        assertFalse(StringUtil.isZero(""), "StringUtil.isZero failed");

        assertTrue(StringUtil.isZero("0"), "StringUtil.isZero failed");
        assertTrue(StringUtil.isZero("000"), "StringUtil.isZero failed");
        assertTrue(StringUtil.isZero("00000000"), "StringUtil.isZero failed");

        assertFalse(StringUtil.isZero("0101"), "StringUtil.isZero failed");
        assertFalse(StringUtil.isZero("101"), "StringUtil.isZero failed");
        assertFalse(StringUtil.isZero("abc"), "StringUtil.isZero failed");
    }

    @Test
    public void testIsZero() {
    }

    @Test
    public void join() {
    }

    @Test
    public void joinSkipBlank() {
    }

    @Test
    public void quote() {
    }

    @Test
    public void testQuote() {
    }

    @Test
    public void camel() {
    }

    @Test
    public void testCamel() {
    }

    @Test
    public void upperCamel() {
    }

    @Test
    public void testUpperCamel() {
    }

    @Test
    public void camelTo() {
    }

    @Test
    public void testCamelTo() {
    }

    @Test
    public void underscore() {
    }

    @Test
    public void lowerUnderscore() {
    }

    @Test
    public void upperUnderscore() {
    }

    @Test
    public void addSlash() {
    }

    @Test
    public void uuid() {
    }

    @Test
    public void startsWith() {
    }

    @Test
    public void testStartsWith() {
    }

    @Test
    public void trim() {
    }

    @Test
    public void contains() {
        assertFalse(StringUtil.contains(null, "a"), "StringUtil.contains failed");
        assertFalse(StringUtil.contains("", "a"), "StringUtil.contains failed");
        assertFalse(StringUtil.contains(" ", "a"), "StringUtil.contains failed");

        assertTrue(StringUtil.contains("abc", "a"), "StringUtil.contains failed");
        assertTrue(StringUtil.contains("cabc", "ab"), "StringUtil.contains failed");

        assertFalse(StringUtil.contains("cabc", "ac"), "StringUtil.contains failed");
    }

    @Test
    public void leftPad() {
    }

    @Test
    public void rightPad() {
    }

    @Test
    public void format() {
    }

    @Test
    public void mask() {
    }

    @Test
    public void testMask() {
    }

    @Test
    public void validateEmail() {
    }

    @Test
    public void maskEmail() {
    }

    @Test
    public void escapeCsvSpecialCharacters() {
    }

    @Test
    public void repeat() {
    }

    @Test
    public void commonsWrappers() {
        assertTrue(StringUtil.isNotEmpty(" "));
        assertFalse(StringUtil.isNotEmpty(null));
        assertTrue(StringUtil.isNotBlank(" a "));
        assertFalse(StringUtil.isNotBlank("  "));

        assertEquals("x", StringUtil.firstNonBlank(null, "x", "y"));
        assertNull(StringUtil.firstNonBlank((String) null));
        assertEquals("d", StringUtil.defaultString(null, "d"));

        assertEquals("ABC", StringUtil.upperCase("abc"));
        assertEquals("abc", StringUtil.lowerCase("ABC"));
        assertEquals("abc", StringUtil.toRootLowerCase("ABC"));

        assertEquals("b", StringUtil.substringAfter("a=b", "="));
        assertEquals("a", StringUtil.substringBefore("a=b", "="));
        assertEquals("a=b", StringUtil.substringBeforeLast("a=b=c", "="));
        assertEquals("c", StringUtil.substringAfterLast("a=b=c", "="));
        assertEquals("x", StringUtil.substringBetween("[x]", "[", "]"));
        assertEquals("abc", StringUtil.left("abcdef", 3));
        assertEquals("def", StringUtil.right("abcdef", 3));
        assertEquals("cde", StringUtil.mid("abcdef", 2, 3));
        assertNull(StringUtil.substringAfter(null, "="));

        assertEquals(1, StringUtil.indexOfIgnoreCase("ABC", "bc"));
        assertEquals(3, StringUtil.lastIndexOf("abcabc", "abc"));
        assertTrue(StringUtil.containsIgnoreCase("ABC", "bc"));
        assertTrue(StringUtil.containsAny("abc", "x", "b"));
        assertTrue(StringUtil.containsOnly("aabb", "ab"));
        assertTrue(StringUtil.containsNone("abc", "xyz"));
        assertTrue(StringUtil.containsWhitespace("a b"));

        assertTrue(StringUtil.startsWithIgnoreCase("ABC", "ab"));
        assertTrue(StringUtil.endsWithAny("abc", "x", "c"));
        assertEquals("config.yml", StringUtil.appendIfMissing("config", ".yml"));
        assertEquals("config.yml", StringUtil.appendIfMissing("config.yml", ".yml"));
        assertEquals("/path", StringUtil.prependIfMissing("path", "/"));

        assertEquals("x.com", StringUtil.removeStart("www.x.com", "www."));
        assertEquals("a", StringUtil.removeEnd("a.xml", ".xml"));
        assertEquals("n", StringUtil.stripAccents("ñ"));
        assertEquals("12", StringUtil.getDigits("a1b2"));
        assertEquals("ab", StringUtil.deleteWhitespace(" a b "));

        assertEquals("bbb", StringUtil.replace("aaa", "a", "b"));
        assertEquals("aBc", StringUtil.replaceChars("abc", 'b', 'B'));
        assertEquals("abc--", StringUtil.replaceIgnoreCase("abcXY", "xy", "--"));

        assertEquals("a...", StringUtil.abbreviate("abcdefg", 4));
        assertEquals("ab--fg", StringUtil.abbreviateMiddle("abcdefg", "--", 6));
        assertEquals("  ab  ", StringUtil.center("ab", 6));
        assertEquals("cba", StringUtil.reverse("abc"));
        assertEquals("a b", StringUtil.normalizeSpace(" a   b "));
        assertEquals(0, StringUtil.length(null));
    }

    @Test
    public void isEmptyAndNotEmptyEdgeCases() {
        assertTrue(StringUtil.isEmpty(null));
        assertTrue(StringUtil.isEmpty(""));
        assertFalse(StringUtil.isEmpty(" "));
        assertFalse(StringUtil.isEmpty("a"));
        assertTrue(StringUtil.isEmpty(new StringBuilder()));
        assertFalse(StringUtil.isEmpty(new StringBuilder("a")));

        assertFalse(StringUtil.notEmpty(null));
        assertFalse(StringUtil.notEmpty(""));
        assertTrue(StringUtil.notEmpty(" "));
    }

    @Test
    public void isNoneEmptyAndIsNoneBlank() {
        assertTrue(StringUtil.isNoneEmpty());
        assertFalse(StringUtil.isNoneEmpty((String) null));
        assertFalse(StringUtil.isNoneEmpty("", "a"));
        assertTrue(StringUtil.isNoneEmpty(" ", "a"));

        assertTrue(StringUtil.isNoneBlank());
        assertFalse(StringUtil.isNoneBlank((String) null));
        assertFalse(StringUtil.isNoneBlank("a", ""));
        assertTrue(StringUtil.isNoneBlank("a", "b"));

        assertFalse(StringUtil.notBlank((String) null));
        assertFalse(StringUtil.notBlank("  "));
        assertTrue(StringUtil.notBlank(" a "));
    }

    @Test
    public void containsSpaceEdgeCases() {
        assertFalse(StringUtil.containsSpace(null));
        assertFalse(StringUtil.containsSpace(""));
        assertTrue(StringUtil.containsSpace(" "));
        assertTrue(StringUtil.containsSpace("a b"));
        assertFalse(StringUtil.containsSpace("ab"));
        assertFalse(StringUtil.containsSpace("a\tb"));
    }

    @Test
    public void truncateStripAndCompareEdgeCases() {
        assertNull(StringUtil.truncate(null, 4));
        assertEquals("abc", StringUtil.truncate("abc", 3));
        assertEquals("ab", StringUtil.truncate("abc", 2));

        assertNull(StringUtil.stripAll(null));
        assertArrayEquals(new String[0], StringUtil.stripAll());
        assertArrayEquals(new String[]{"a", null, "b"}, StringUtil.stripAll(" a ", null, "b "));

        assertEquals(0, StringUtil.compare(null, null));
        assertEquals(-1, StringUtil.compare(null, "a"));
        assertEquals(1, StringUtil.compare("a", null));
        assertTrue(StringUtil.compare("a", "b") < 0);
        assertTrue(StringUtil.compare("b", "a") > 0);

        assertEquals(0, StringUtil.compareIgnoreCase("A", "a"));
        assertEquals(-1, StringUtil.compareIgnoreCase(null, "A"));
        assertEquals(1, StringUtil.compareIgnoreCase("B", null));
        assertTrue(StringUtil.compareIgnoreCase("A", "B") < 0);
    }

    @Test
    public void defaultsAndControlCharacters() {
        assertEquals("d", StringUtil.defaultIfBlank(null, "d"));
        assertEquals("d", StringUtil.defaultIfBlank(" ", "d"));
        assertEquals("a", StringUtil.defaultIfBlank("a", "d"));
        assertEquals("a", StringUtil.defaultIfBlank("a", null));
        assertNull(StringUtil.defaultIfBlank(null, null));

        assertEquals("", StringUtil.defaultString(null));
        assertEquals("a", StringUtil.defaultString("a"));

        assertFalse(StringUtil.containControlCharacter(""));
        assertFalse(StringUtil.containControlCharacter("abc"));
        assertFalse(StringUtil.containControlCharacter("中文"));
        assertTrue(StringUtil.containControlCharacter("a\tb"));
        assertTrue(StringUtil.containControlCharacter("a\nb"));
        assertTrue(StringUtil.containControlCharacter("a\u0085b"));
        assertThrows(NullPointerException.class, () -> StringUtil.containControlCharacter(null));
    }

    @Test
    public void commonsWrappersAdditions() {
        assertTrue(StringUtil.isAlpha("abc"));
        assertFalse(StringUtil.isAlpha("ab1"));
        assertTrue(StringUtil.isAlphanumericSpace("ab 1"));
        assertFalse(StringUtil.isNumericSpace("1 a"));
        assertTrue(StringUtil.isAllLowerCase("abc"));
        assertTrue(StringUtil.isAllUpperCase("ABC"));
        assertTrue(StringUtil.isWhitespace(" \t"));
        assertTrue(StringUtil.isMixedCase("aB"));
        assertFalse(StringUtil.isMixedCase("ab"));
        assertTrue(StringUtil.isAsciiPrintable("abc!"));
        assertFalse(StringUtil.isAsciiPrintable("中文"));

        assertEquals("ABC def", StringUtil.swapCase("abc DEF"));
        assertEquals("abc", StringUtil.rotate("abc", 3));
        assertEquals("ab", StringUtil.chomp("ab\n"));
        assertEquals("ab", StringUtil.chomp("ab\r\n"));
        assertEquals("ab", StringUtil.chop("abc"));
        assertEquals("'ab'", StringUtil.wrap("ab", '\''));
        assertEquals("ab", StringUtil.unwrap("'ab'", '\''));
        assertEquals("'ab'", StringUtil.wrapIfMissing("ab", "'"));
        assertEquals("'ab'", StringUtil.wrapIfMissing("'ab'", "'"));

        assertEquals(1, StringUtil.ordinalIndexOf("a-b-c", "-", 1));
        assertEquals(2, StringUtil.indexOfAnyBut("aab", 'a'));
        assertEquals(2, StringUtil.indexOfDifference("abc", "abx"));
        assertEquals(2, StringUtil.lastIndexOfAny("abc", "x", "c"));
        assertTrue(StringUtil.containsAnyIgnoreCase("abc", "B"));
        assertTrue(StringUtil.equalsAny("abc", "x", "abc"));
        assertTrue(StringUtil.equalsAnyIgnoreCase("ABC", "x", "abc"));
        assertEquals("d", StringUtil.difference("abc", "abd"));
        assertEquals("ab-", StringUtil.getCommonPrefix("ab-x", "ab-y"));
        assertEquals("x", StringUtil.getIfBlank("  ", () -> "x"));
        assertEquals("v", StringUtil.getIfEmpty("v", () -> "y"));

        assertEquals("   42", StringUtil.leftPad("42", 5));
        assertEquals("00042", StringUtil.leftPad("42", 5, '0'));
        assertEquals("42**", StringUtil.rightPad("42", 4, '*'));
        assertEquals(2, StringUtil.countMatches("aXbXc", 'X'));
        assertEquals("b-a", StringUtil.reverseDelimited("a-b", '-'));

        assertArrayEquals(new String[]{"a", "b", "c"}, StringUtil.splitByWholeSeparator("a b c", " "));
        assertArrayEquals(new String[]{"ab", "Cd", "Ef"}, StringUtil.splitByCharacterTypeCamelCase("abCdEf"));

        assertEquals("aXcabc", StringUtil.replaceOnce("abcabc", "b", "X"));
        assertEquals("XXc", StringUtil.replaceEach("abc", new String[]{"a", "b"}, new String[]{"X", "X"}));
        assertEquals("a.c", StringUtil.replaceAll("abc", "b", "."));
        assertEquals("a.c", StringUtil.replaceFirst("abc", "b", "."));
        assertEquals("ac", StringUtil.removeAll("abc", "b"));
        assertEquals("ac", StringUtil.removeFirst("abc", "b"));

        assertEquals("x", StringUtil.substringBetween("axa", "a"));
    }

    @Test
    public void toBooleanWrappers() {
        // commons accepts true/on/yes/y/t case-insensitively
        assertTrue(StringUtil.toBoolean("true"));
        assertTrue(StringUtil.toBoolean("TRUE"));
        assertTrue(StringUtil.toBoolean("yes"));
        assertTrue(StringUtil.toBoolean("On"));
        assertTrue(StringUtil.toBoolean("y"));
        assertFalse(StringUtil.toBoolean("false"));
        assertFalse(StringUtil.toBoolean("x"));
        assertFalse(StringUtil.toBoolean(""));
        assertFalse(StringUtil.toBoolean(null));
    }

    @Test
    public void ltrimAndRtrimWithShortStrings() {
        // a string shorter than the affix comes back unchanged, not out of bounds
        assertEquals("ab", StringUtil.ltrim("ab", "abc"));
        assertEquals("ab", StringUtil.rtrim("ab", "abcdef"));

        assertEquals("abcdef", StringUtil.ltrim("abcdef", "x"));
        assertEquals("abcdef", StringUtil.rtrim("abcdef", "x"));
    }

    @Test
    public void joinSkipBlankSkipsNullElements() {
        assertEquals("a,b", StringUtil.joinSkipBlank(",", "a", null, "b"));
        assertEquals("a,b", StringUtil.joinSkipBlank(",", null, "a", " ", "b", ""));
    }

    @Test
    public void unescapeHtmlReversesTheEscape() {
        assertEquals("<a b='c'>", StringUtil.unescapeHtml("&lt;a b=&#39;c&#39;&gt;"));
        assertEquals("a&b", StringUtil.unescapeHtml("a&amp;b"));
        assertEquals("<a>", StringUtil.unescapeHtml(StringUtil.escapeHtml("<a>")), "escape and unescape are inverse");

        assertEquals("  ", StringUtil.unescapeHtml("  "), "blank input comes back unchanged");
        assertNull(StringUtil.unescapeHtml(null));
    }

    @Test
    public void unescapeXmlReversesTheEscape() {
        assertEquals("<a>&b</a>", StringUtil.unescapeXml("&lt;a&gt;&amp;b&lt;/a&gt;"));
        assertNull(StringUtil.unescapeXml(null));
    }

    @Test
    public void nanoIdHasTheDocumentedShape() {
        String id = StringUtil.nanoId();
        assertEquals(21, id.length());
        assertTrue(id.matches("[A-Za-z0-9_-]+"), "url-safe alphabet: " + id);

        assertEquals(10, StringUtil.nanoId(10).length());
    }
}
