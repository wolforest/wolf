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
    public void blankAndNullPassThrough() {
        assertNull(EscapeUtil.escapeHtml(null));
        assertEquals("", EscapeUtil.escapeHtml(""));
        assertEquals(" ", EscapeUtil.escapeHtml(" "));
        assertNull(EscapeUtil.unescapeXml(null));

        assertNull(EscapeUtil.escapeJava(null));
        assertNull(EscapeUtil.unescapeJson(null));
    }
}
