package cn.coderule.common.util.lang.text;

import java.util.List;

/**
 * Regex helpers on pre-compiled-free patterns. Matches are full matches, like
 * {@link StringUtil#match}; use {@link #contains} to search inside a text.
 */
public class RegexUtil {

    /** the whole text must match */
    public static boolean isMatch(String regex, CharSequence text) {
        return cn.hutool.core.util.ReUtil.isMatch(regex, text);
    }

    /** a matching part inside the text is enough */
    public static boolean contains(String regex, CharSequence text) {
        return cn.hutool.core.util.ReUtil.contains(regex, text);
    }

    /** group 1 of the first match; null when the pattern does not match */
    public static String getGroup1(String regex, CharSequence text) {
        return cn.hutool.core.util.ReUtil.getGroup1(regex, text);
    }

    /** group 1 of every match */
    public static List<String> findAllGroup1(String regex, CharSequence text) {
        return cn.hutool.core.util.ReUtil.findAllGroup1(regex, text);
    }

    /** how many times the pattern matches */
    public static int count(String regex, CharSequence text) {
        return cn.hutool.core.util.ReUtil.count(regex, text);
    }

    /** escapes regex metacharacters, so the result matches the literal text */
    public static String escape(CharSequence text) {
        return cn.hutool.core.util.ReUtil.escape(text);
    }
}
