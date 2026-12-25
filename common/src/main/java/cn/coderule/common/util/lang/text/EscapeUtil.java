package cn.coderule.common.util.lang.text;

import com.google.common.html.HtmlEscapers;
import org.apache.commons.lang3.StringEscapeUtils;

/**
 * Escape and unescape helpers: Guava escapes html, commons-lang3 handles the unescape and the
 * xml/java/json pairs. Blank input passes through unchanged; the commons methods return null
 * for null.
 */
public class EscapeUtil {

    // ---------- guava thin wrappers: HtmlEscapers ----------
    public static String escapeHtml(String html) {
        if (StringUtil.isBlank(html)) {
            return html;
        }
        return HtmlEscapers.htmlEscaper().escape(html);
    }

    // ---------- commons-lang3 thin wrappers: StringEscapeUtils ----------
    /** named entities like &amp; and numeric ones like &#39; both decode */
    public static String unescapeHtml(String html) {
        if (StringUtil.isBlank(html)) {
            return html;
        }
        return StringEscapeUtils.unescapeHtml4(html);
    }

    public static String escapeXml(String xml) {
        if (StringUtil.isBlank(xml)) {
            return xml;
        }
        return StringEscapeUtils.escapeXml10(xml);
    }

    public static String unescapeXml(String xml) {
        if (StringUtil.isBlank(xml)) {
            return xml;
        }
        return StringEscapeUtils.unescapeXml(xml);
    }

    public static String escapeJava(String str) {
        return StringEscapeUtils.escapeJava(str);
    }

    public static String unescapeJava(String str) {
        return StringEscapeUtils.unescapeJava(str);
    }

    public static String escapeJson(String str) {
        return StringEscapeUtils.escapeJson(str);
    }

    public static String unescapeJson(String str) {
        return StringEscapeUtils.unescapeJson(str);
    }
}
