package cn.coderule.common.util.lang.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class EscapeUtilTest {

    @Test
    public void htmlEscapesAndUnescapes() {
        assertEquals("&lt;b&gt;", EscapeUtil.escapeHtml("<b>"));
        assertEquals("<b>", EscapeUtil.unescapeHtml("&lt;b&gt;"));
        assertEquals("&", EscapeUtil.unescapeHtml("&amp;"));
        assertEquals("'", EscapeUtil.unescapeHtml("&#39;"));
    }

    @Test
    public void xmlEscapesAndUnescapes() {
        assertEquals("&lt;a&gt;", EscapeUtil.escapeXml("<a>"));
        assertEquals("<a>", EscapeUtil.unescapeXml("&lt;a&gt;"));
    }

    @Test
    public void javaAndJsonRoundTrip() {
        assertEquals("a\\\"b", EscapeUtil.escapeJava("a\"b"));
        assertEquals("a\"b", EscapeUtil.unescapeJava("a\\\"b"));

        assertEquals("a\\\"b", EscapeUtil.escapeJson("a\"b"));
        assertEquals("a\"b", EscapeUtil.unescapeJson("a\\\"b"));
    }

    @Test
    public void htmlEntitiesDecode() {
        assertEquals("\u00a0", EscapeUtil.unescapeHtml("&nbsp;"), "a named entity");
        assertEquals("©", EscapeUtil.unescapeHtml("&copy;"));
        assertEquals("é", EscapeUtil.unescapeHtml("&#233;"), "a numeric entity");
    }

    @Test
    public void javaEscapesControlCharactersAndNonAscii() {
        assertEquals("a\\nb", EscapeUtil.escapeJava("a\nb"));
        assertEquals("a\nb", EscapeUtil.unescapeJava("a\\nb"));
        assertEquals("\\u4E2D", EscapeUtil.escapeJava("中"), "four hex digits, upper case");
        assertEquals("中", EscapeUtil.unescapeJava("\\u4e2d"), "either case is read back");
    }

    @Test
    public void jsonEscapesTheDeleteCharacter() {
        // JSON leaves the choice for U+007F; it is escaped here, like the other control characters
        assertEquals("a\\u007Fb", EscapeUtil.escapeJson("a\u007fb"));
        assertEquals("a\u007fb", EscapeUtil.unescapeJson("a\\u007Fb"));
    }

    @Test
    public void blankAndNullPassThrough() {
        assertNull(EscapeUtil.escapeHtml(null));
        assertEquals("", EscapeUtil.escapeHtml(""));
        assertEquals(" ", EscapeUtil.escapeHtml(" "));
        assertNull(EscapeUtil.unescapeXml(null));

        assertNull(EscapeUtil.escapeJava(null));
        assertNull(EscapeUtil.unescapeJson(null));
    }
}
