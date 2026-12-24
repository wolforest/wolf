package cn.coderule.common.util.lang;

import com.google.common.base.CaseFormat;
import com.google.common.base.CharMatcher;
import com.google.common.base.Joiner;
import com.google.common.base.Splitter;
import com.google.common.html.HtmlEscapers;
import cn.hutool.core.util.EscapeUtil;
import cn.hutool.core.util.IdUtil;
import java.util.ArrayList;
import java.util.List;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * com.wolf.common.util
 *
 * @author Wingle
 * @since 2019/12/10 9:51 上午
 **/
@Slf4j
public class StringUtil {
    public static final String DEFAULT_DELIMITER = "";
    public static final String EMPTY = "";
    public static final String ZERO = "0";
    public static final String BLANK = " ";
    public static final String COMMA = ",";
    public static final String COLON = ":";
    public static final String QUOTE = "`";
    public static final String UNDERSCORE = "_";
    private static final String EMAIL_REGEX_PATTERN_RFC5322 = "^[a-zA-Z0-9_!#$%&'*+/=?`{|}~^.-]+@[a-zA-Z0-9.-]+$";

    private final static char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();


    public static boolean isEmpty(CharSequence cs) {
        return StringUtils.isEmpty(cs);
    }

    public static boolean notEmpty(CharSequence s) {
        return StringUtils.isNotEmpty(s);
    }

    public static boolean isAllEmpty(final CharSequence... css) {
        return StringUtils.isAllEmpty(css);
    }

    public static boolean isAnyEmpty(final CharSequence... css) {
        return StringUtils.isAnyEmpty(css);
    }

    public static boolean isNoneEmpty(final CharSequence... css) {
        return StringUtils.isNoneEmpty(css);
    }

    public static boolean isAllBlank(final CharSequence... css) {
        return StringUtils.isAllBlank(css);
    }

    public static boolean isAnyBlank(final CharSequence... css) {
        return StringUtils.isAnyBlank(css);
    }

    public static boolean isNoneBlank(final CharSequence... css) {
        return StringUtils.isNoneBlank(css);
    }

    public static boolean notBlank(Object s) {
        return !isBlank(s);
    }

    public static boolean isBlank(Object s) {
        if (!(s instanceof CharSequence)) {
            return true;
        }

        return isBlank((CharSequence) s);
    }

    public static boolean isBlank(CharSequence s) {
        return StringUtils.isBlank(s);
    }

    public static boolean notBlank(String s) {
        return StringUtils.isNotBlank(s);
    }


    public static boolean isZero(String s) {
        return isZero(s, false);
    }

    public static boolean isZero(String s, boolean trim) {
        if (isBlank(s)) {
            return false;
        }

        if (ZERO.equalsIgnoreCase(s)) {
            return true;
        }

        String target = trim ? s.trim() : s;
        for (int i = 0, l = target.length(); i < l; i++) {
            char c = target.charAt(i);
            if (c != '0') {
                return false;
            }
        }

        return true;
    }

    public static boolean isTrue(String s) {
        return "true".equalsIgnoreCase(s);
    }

    public static boolean isFalse(String s) {
        return "false".equalsIgnoreCase(s);
    }

    public static boolean containsSpace(String s) {
        return StringUtils.contains(s, ' ');
    }

    public static String join(Object f, @Nullable Object s, Object... r) {
        return joinWith(DEFAULT_DELIMITER, f, s, r);
    }

    public static String joinWith(String delimiter, Iterable<?> parts) {
        if (delimiter == null) {
            delimiter = DEFAULT_DELIMITER;
        }

        Joiner joiner = Joiner.on(delimiter).skipNulls();
        return joiner.join(parts);
    }

    public static String joinWith(String delimiter, Object f, @Nullable Object s, Object... r) {
        if (delimiter == null) {
            delimiter = DEFAULT_DELIMITER;
        }

        Joiner joiner = Joiner.on(delimiter).skipNulls();
        return joiner.join(f, s, r);
    }

    public static String joinSkipBlank(String delimiter, Object... r) {
        StringBuilder sb = new StringBuilder();
        String s;
        boolean isFirst = true;
        for (Object o : r) {
            if (null == o) {
                continue;
            }

            s = o.toString();
            if (isBlank(s)) {
                continue;
            }

            if (!isFirst) {
                sb.append(delimiter);
            }

            sb.append(s);
            isFirst = false;
        }

        return sb.toString();
    }

    public static String quote(String keyword) {
        return quote(keyword, false);
    }

    public static String quote(String keyword, boolean isColumnsString) {
        if ("*".equals(keyword.trim())) {
            return keyword;
        }

        if (!isColumnsString) {
            return join(QUOTE, keyword.trim(), QUOTE);
        }

        String[] keywords = keyword.split(COMMA);
        StringBuilder result = new StringBuilder();

        boolean isFirst = true;
        for (String s : keywords) {
            if (!isFirst) {
                result.append(COMMA);
            }
            isFirst = false;

            result.append(QUOTE).append(s.trim()).append(QUOTE);
        }

        return result.toString();
    }

    public static String trim(String s) {
        return StringUtils.trim(s);
    }

    public static String trimToNull(String s) {
        return StringUtils.trimToNull(s);
    }

    public static String trimToEmpty(String s) {
        return StringUtils.trimToEmpty(s);
    }

    public static String truncate(final String str, final int maxWidth) {
        return StringUtils.truncate(str, maxWidth);
    }

    public static String truncate(final String str, final int offset, final int maxWidth) {
        return StringUtils.truncate(str, offset, maxWidth);
    }

    public static boolean isNumeric(String s) {
        return StringUtils.isNumeric(s);
    }

    public static String strip(final String str, final String stripChars) {
        return StringUtils.strip(str, stripChars);
    }

    public static String strip(String s) {
        return StringUtils.strip(s);
    }

    public static String stripToNull(String s) {
        return StringUtils.stripToNull(s);
    }

    public static String stripStart(final String str, final String stripChars) {
        return StringUtils.stripStart(str, stripChars);
    }

    public static String stripEnd(final String str, final String stripChars) {
        return StringUtils.stripEnd(str, stripChars);
    }

    public static String[] stripAll(final String... strs) {
        return StringUtils.stripAll(strs);
    }

    public static boolean equals(final CharSequence cs1, final CharSequence cs2) {
        return StringUtils.equals(cs1, cs2);
    }

    public static boolean equalsIgnoreCase(final CharSequence cs1, final CharSequence cs2) {
        return StringUtils.equalsIgnoreCase(cs1, cs2);
    }

    public static String[] stripAll(final String[] strs, final String stripChars) {
        return StringUtils.stripAll(strs, stripChars);
    }

    public static int compare(final String str1, final String str2) {
        return StringUtils.compare(str1, str2);
    }

    public static int compare(final String str1, final String str2, final boolean nullIsLess) {
        return StringUtils.compare(str1, str2, nullIsLess);
    }

    public static int compareIgnoreCase(final String str1, final String str2) {
        return StringUtils.compareIgnoreCase(str1, str2);
    }

    public static int compareIgnoreCase(final String str1, final String str2, final boolean nullIsLess) {
        return StringUtils.compareIgnoreCase(str1, str2, nullIsLess);
    }

    public static String ltrim(String s, String prefix) {
        int prefixLen = prefix.length();
        if (0 == prefixLen) {
            return s;
        }

        // startsWith also covers a string shorter than the prefix
        if (!s.startsWith(prefix)) {
            return s;
        }

        return s.substring(prefixLen);
    }

    public static String rtrim(String s, String suffix) {
        int suffixLen = suffix.length();
        if (0 == suffixLen) {
            return s;
        }

        // endsWith also covers a string shorter than the suffix
        if (!s.endsWith(suffix)) {
            return s;
        }

        return s.substring(0, s.length() - suffixLen);
    }

    public static String substringFrom(String s, String separator) {
        return substringFrom(s, separator, false);
    }

    public static String substringFrom(String s, String separator, boolean originForNone) {
        if (s == null || null == separator) {
            throw new IllegalArgumentException("null args for substringFrom");
        }

        int pos = s.indexOf(separator);
        if (-1 == pos) {
            return originForNone ? s : "";
        }

        return s.substring(pos + separator.length());
    }

    public static String substringLastFrom(String s, String separator) {
        return substringLastFrom(s, separator, false);
    }

    public static String substringLastFrom(String s, String separator, boolean originForNone) {
        if (s == null || null == separator) {
            throw new IllegalArgumentException("null args for substringFrom");
        }

        int pos = s.lastIndexOf(separator);
        if (-1 == pos) {
            return originForNone ? s : "";
        }

        return s.substring(pos + separator.length());
    }

    public static String substringTo(String s, String separator) {
        return substringTo(s, separator, false);
    }

    public static String substringTo(String s, String separator, boolean originForNone) {
        if (s == null || null == separator) {
            throw new IllegalArgumentException("null args for substringTo");
        }

        int pos = s.indexOf(separator);
        if (-1 == pos) {
            return originForNone ? s : "";
        }

        return s.substring(0, pos);
    }

    public static String substringLastTo(String s, String separator) {
        return substringLastTo(s, separator, false);
    }

    public static String substringLastTo(String s, String separator, boolean originForNone) {
        if (s == null || null == separator) {
            throw new IllegalArgumentException("null args for substringTo");
        }

        int pos = s.lastIndexOf(separator);
        if (-1 == pos) {
            return originForNone ? s : "";
        }

        return s.substring(0, pos);
    }

    public static String substringToBlank(String s, int len) {
        if (isBlank(s) || s.length() <= len) {
            return s;
        }

        int blankPos = s.indexOf(BLANK, len);
        if (blankPos <= 0) {
            return s.substring(0, len);
        }

        return s.substring(0, blankPos);
    }

    public static String substring(String s, int start) {
        return StringUtils.substring(s, start);
    }

    public static String substring(String str, int start, int end) {
        return StringUtils.substring(str, start, end);
    }

    public static String camel(String s) {
        return lowerCamel(s);
    }

    public static String camel(String s, String separator) {
        return lowerCamel(s, separator);
    }

    public static String lowerCamel(String s, String separator) {
        if (null == separator || separator.equals(UNDERSCORE)) {
            return lowerCamel(s);
        }
        return lowerCamel(s.replace(separator, UNDERSCORE));
    }

    public static String lowerCamel(String s) {
        return CaseFormat.LOWER_UNDERSCORE.to(CaseFormat.LOWER_CAMEL, s);
    }

    public static String upperCamel(String s, String separator) {
        if (null == separator || separator.equals(UNDERSCORE)) {
            return upperCamel(s);
        }
        return upperCamel(s.replace(separator, UNDERSCORE));
    }

    public static String upperCamel(String s) {
        return CaseFormat.LOWER_UNDERSCORE.to(CaseFormat.UPPER_CAMEL, s);
    }

    public static String camelTo(String s) {
        return camelTo(s, null);
    }

    public static String camelTo(String s, String separator) {
        String result = underscore(s);
        if (null == separator || separator.equals(UNDERSCORE)) {
            return result;
        }

        return result.replace(UNDERSCORE, separator);
    }

    public static String underscore(String s) {
        return lowerUnderscore(s);
    }

    public static String lowerUnderscore(String s) {
        return CaseFormat.LOWER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, s);
    }

    public static String upperUnderscore(String s) {
        return CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_UNDERSCORE, s);
    }

    public static String capitalize(String str) {
        if (str == null) {
            return null;
        }

        char[] ch = str.toCharArray();
        if (0 == ch.length) {
            return str;
        }

        if (ch[0] >= 'a' && ch[0] <= 'z') {
            ch[0] = (char) (ch[0] - 32);
        } else {
            return str;
        }

        return new String(ch);
    }

    public static String uncapitalize(String str) {
        if (str == null) {
            return null;
        }

        char[] ch = str.toCharArray();
        if (0 == ch.length) {
            return str;
        }

        if (ch[0] >= 'A' && ch[0] <= 'Z') {
            ch[0] = (char) (ch[0] + 32);
        } else {
            return str;
        }

        return new String(ch);
    }

    public static String ucWords(String s) {
        return ucWords(s, BLANK);
    }

    public static String ucWords(String s, String separator) {
        if (isBlank(s)) {
            return s;
        }

        String[] sArray = split(s, separator);
        for (int i = 0, len = sArray.length; i < len; i++) {
            sArray[i] = capitalize(sArray[i]);
        }

        return String.join(separator, sArray);
    }

    public static String lcWords(String s) {
        return lcWords(s, BLANK);
    }

    public static String lcWords(String s, String separator) {
        if (isBlank(s)) {
            return s;
        }

        String[] sArray = split(s, separator);
        for (int i = 0, len = sArray.length; i < len; i++) {
            if (isEmpty(sArray[i])) {
                continue;
            }
            sArray[i] = uncapitalize(sArray[i]);
        }

        return String.join(separator, sArray);
    }

    public static String addSlash(String s) {
        return s;
    }

    public static String[] split(String s, String separator) {
        return split(s, separator, false);
    }

    public static String[] split(String s, String separator, boolean trim) {
        if (isEmpty(separator)) {
            return new String[]{s};
        }

        Iterable<String> i = Splitter.on(separator).split(s);
        List<String> list = new ArrayList<String>();
        for (String item : i) {
            if (trim && StringUtil.notBlank(item)) {
                list.add(item.trim());
            } else {
                list.add(item);
            }
        }
        return list.toArray(new String[0]);
    }

    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    // ---------- hutool thin wrappers: IdUtil ----------
    /** a 21-char URL-safe id (A-Za-z0-9_-), from a secure random */
    public static String nanoId() {
        return IdUtil.nanoId();
    }

    /** the alphabet is A-Za-z0-9_-; ids below 9 chars carry no collision safety */
    public static String nanoId(int length) {
        return IdUtil.nanoId(length);
    }

    public static String remove(String s, @NonNull Collection<String> subs) {
        if (subs.isEmpty()) {
            throw new IllegalArgumentException("StringUtil.remove subs can't be empty");
        }

        for (String sub : subs) {
            s = s.replaceAll(StringUtil.join("(?i)", sub), "");
        }

        return s;
    }

    public static String remove(String s, String... subs) {
        if (subs.length == 0) {
            throw new IllegalArgumentException("StringUtil.remove subs can't be empty");
        }

        return remove(s, Arrays.asList(subs));
    }

    public static String replace(String s, @NonNull Map<String, String> map) {
        if (map.isEmpty()) {
            return s;
        }

        String key;
        for (Map.Entry<String, String> entry : map.entrySet()) {
            key = StringUtil.join("(?i)", entry.getKey());
            s = s.replaceAll(key, entry.getValue());
        }

        return s;
    }

    public static boolean startsWith(@NonNull String s, @NonNull String separator) {
        return startsWith(s, separator, false);
    }

    public static boolean startsWith(@NonNull String s, @NonNull String separator, boolean trim) {
        String target = s;
        if (trim) {
            target = s.trim();
        }

        return target.startsWith(separator);
    }

    public static boolean contains(String s, @NonNull String sub) {
        if (StringUtil.isBlank(s)) {
            return false;
        }

        return s.contains(sub);
    }

    public static boolean endsWith(@NonNull String s, @NonNull String separator) {
        return endsWith(s, separator, false);
    }

    public static boolean endsWith(@NonNull String s, @NonNull String separator, boolean trim) {
        String target = s;
        if (trim) {
            target = s.trim();
        }

        return target.endsWith(separator);
    }

    public static String leftPad(String str, int size, String padStr) {
        return StringUtils.leftPad(str, size, padStr);
    }

    public static String rightPad(String str, int size, String padStr) {
        return StringUtils.rightPad(str, size, padStr);
    }

    public static String format(String format, Object... args) {
        return String.format(format, args);
    }

    public static String mask(String str) {
        return mask(str, '*', 4);
    }

    public static String mask(String str, char maskChar, int maskLength) {
        if (null == str || isEmpty(str)) {
            return "";
        }

        StringBuilder mask = new StringBuilder(maskLength);
        mask.append(String.valueOf(maskChar).repeat(Math.max(0, maskLength + 1)));

        int len = str.length();
        if (len <= maskLength) {
            return join(str.substring(0, 1), mask.toString());
        }

        int head = (len % maskLength) / 2 <= 1 ? 1 : 2;
        int tail = str.length() - head;

        return join(str.substring(0, head), mask.toString(), str.substring(tail));
    }

    public static boolean match(String s, String pattern) {
        return Pattern.compile(pattern)
                .matcher(s)
                .matches();
    }

    public static boolean validateEmail(String email) {
        if (StringUtil.isBlank(email)) {
            return false;
        }

        return Pattern.compile(EMAIL_REGEX_PATTERN_RFC5322)
                .matcher(email)
                .matches();
    }

    public static String maskEmail(String email) {
        if (!validateEmail(email)) {
            return email;
        }

        String[] arr = email.split("@");
        if (arr.length != 2) {
            return email;
        }

        String maskedAccount = mask(arr[0]);
        return StringUtil.joinWith("@", maskedAccount, arr[1]);
    }

    public static String escapeHtml(String html) {
        if (isBlank(html)) {
            return html;
        }
        return HtmlEscapers.htmlEscaper().escape(html);
    }

    // ---------- hutool thin wrappers: EscapeUtil (unescape) ----------
    /** the counterpart of escapeHtml; named entities like &amp; and numeric ones like &#39; both decode */
    public static String unescapeHtml(String html) {
        if (isBlank(html)) {
            return html;
        }
        return EscapeUtil.unescapeHtml4(html);
    }

    public static String unescapeXml(String xml) {
        if (isBlank(xml)) {
            return xml;
        }
        return EscapeUtil.unescapeXml(xml);
    }

    public static String escapeCsvSpecialCharacters(String data) {
        if (isBlank(data)) {
            return data;
        }

        String escapedData = data.replaceAll("\\R", " ");
        if (data.contains(",") || data.contains("\"") || data.contains("'")) {
            data = data.replace("\"", "\"\"");
            escapedData = "\"" + data + "\"";
        }
        return escapedData;
    }

    public static String repeat(String base, int n) {
        if (n < 1) {
            return base;
        }

        return base + base.repeat(n - 1);
    }

    public static int countMatches(CharSequence str, CharSequence sub) {
        return StringUtils.countMatches(str, sub);
    }

    public static String exceptionToString(final Throwable e) {
        StringBuilder sb = new StringBuilder();
        if (e != null) {
            sb.append(e);

            StackTraceElement[] stackTrace = e.getStackTrace();
            if (stackTrace != null && stackTrace.length > 0) {
                StackTraceElement element = stackTrace[0];
                sb.append(", ");
                sb.append(element.toString());
            }
        }
        return sb.toString();
    }

    public static boolean isAscii(byte[] subject) {
        if (subject == null) {
            return false;
        }
        for (byte b : subject) {
            if (b < 32 || b > 126) {
                return false;
            }
        }
        return true;
    }

    public static <T extends CharSequence> T defaultIfBlank(T str, T defaultStr) {
        return StringUtils.defaultIfBlank(str, defaultStr);
    }

    public static <T extends CharSequence> T defaultIfEmpty(T str, T defaultStr) {
        return StringUtils.defaultIfEmpty(str, defaultStr);
    }

    public static String defaultString(String str) {
        return StringUtils.defaultString(str);
    }

    public static void writeInt(char[] buffer, int pos, int value) {
        for (int moveBits = 28; moveBits >= 0; moveBits -= 4) {
            buffer[pos++] = HEX_ARRAY[(value >>> moveBits) & 0x0F];
        }
    }

    public static void writeShort(char[] buffer, int pos, int value) {
        for (int moveBits = 12; moveBits >= 0; moveBits -= 4) {
            buffer[pos++] = HEX_ARRAY[(value >>> moveBits) & 0x0F];
        }
    }

    public static String bytes2string(byte[] src) {
        char[] hexChars = new char[src.length * 2];
        for (int j = 0; j < src.length; j++) {
            int v = src[j] & 0xFF;
            hexChars[j * 2] = HEX_ARRAY[v >>> 4];
            hexChars[j * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars);
    }

    @Deprecated
    public static byte[] string2bytes(String hexString) {
        if (hexString == null || hexString.isEmpty()) {
            return null;
        }
        hexString = hexString.toUpperCase();
        int length = hexString.length() / 2;
        char[] hexChars = hexString.toCharArray();
        byte[] d = new byte[length];
        for (int i = 0; i < length; i++) {
            int pos = i * 2;
            d[i] = (byte) (charToByte(hexChars[pos]) << 4 | charToByte(hexChars[pos + 1]));
        }
        return d;
    }

    private static byte charToByte(char c) {
        return (byte) "0123456789ABCDEF".indexOf(c);
    }

    public static boolean containControlCharacter(String data) {
        return CharMatcher.javaIsoControl().matchesAnyOf(data);
    }

    // ---------- commons-lang3 thin wrappers: empty / blank ----------
    public static boolean isNotEmpty(CharSequence cs) {
        return StringUtils.isNotEmpty(cs);
    }

    public static boolean isNotBlank(CharSequence cs) {
        return StringUtils.isNotBlank(cs);
    }

    @SafeVarargs
    public static <T extends CharSequence> T firstNonBlank(T... values) {
        return StringUtils.firstNonBlank(values);
    }

    @SafeVarargs
    public static <T extends CharSequence> T firstNonEmpty(T... values) {
        return StringUtils.firstNonEmpty(values);
    }

    public static String defaultString(String str, String defaultStr) {
        return StringUtils.defaultString(str, defaultStr);
    }

    // ---------- commons-lang3 thin wrappers: case ----------
    public static String upperCase(String str) {
        return StringUtils.upperCase(str);
    }

    public static String lowerCase(String str) {
        return StringUtils.lowerCase(str);
    }

    public static String toRootLowerCase(String str) {
        return StringUtils.toRootLowerCase(str);
    }

    public static String toRootUpperCase(String str) {
        return StringUtils.toRootUpperCase(str);
    }

    // ---------- commons-lang3 thin wrappers: substring family ----------
    public static String substringBefore(String str, String separator) {
        return StringUtils.substringBefore(str, separator);
    }

    public static String substringAfter(String str, String separator) {
        return StringUtils.substringAfter(str, separator);
    }

    public static String substringBeforeLast(String str, String separator) {
        return StringUtils.substringBeforeLast(str, separator);
    }

    public static String substringAfterLast(String str, String separator) {
        return StringUtils.substringAfterLast(str, separator);
    }

    public static String substringBetween(String str, String open, String close) {
        return StringUtils.substringBetween(str, open, close);
    }

    public static String[] substringsBetween(String str, String open, String close) {
        return StringUtils.substringsBetween(str, open, close);
    }

    public static String left(String str, int len) {
        return StringUtils.left(str, len);
    }

    public static String right(String str, int len) {
        return StringUtils.right(str, len);
    }

    public static String mid(String str, int pos, int len) {
        return StringUtils.mid(str, pos, len);
    }

    // ---------- commons-lang3 thin wrappers: index ----------
    public static int indexOf(CharSequence seq, CharSequence searchSeq) {
        return StringUtils.indexOf(seq, searchSeq);
    }

    public static int indexOfIgnoreCase(CharSequence str, CharSequence searchStr) {
        return StringUtils.indexOfIgnoreCase(str, searchStr);
    }

    public static int lastIndexOf(CharSequence seq, CharSequence searchSeq) {
        return StringUtils.lastIndexOf(seq, searchSeq);
    }

    public static int lastIndexOfIgnoreCase(CharSequence str, CharSequence searchStr) {
        return StringUtils.lastIndexOfIgnoreCase(str, searchStr);
    }

    public static int indexOfAny(CharSequence cs, CharSequence... searchCharSequences) {
        return StringUtils.indexOfAny(cs, searchCharSequences);
    }

    // ---------- commons-lang3 thin wrappers: contains ----------
    public static boolean containsIgnoreCase(CharSequence str, CharSequence searchStr) {
        return StringUtils.containsIgnoreCase(str, searchStr);
    }

    public static boolean containsAny(CharSequence cs, CharSequence... searchCharSequences) {
        return StringUtils.containsAny(cs, searchCharSequences);
    }

    public static boolean containsNone(CharSequence cs, String invalidChars) {
        return StringUtils.containsNone(cs, invalidChars);
    }

    public static boolean containsOnly(CharSequence cs, String valid) {
        return StringUtils.containsOnly(cs, valid);
    }

    public static boolean containsWhitespace(CharSequence seq) {
        return StringUtils.containsWhitespace(seq);
    }

    // ---------- commons-lang3 thin wrappers: prefix / suffix ----------
    public static boolean startsWithIgnoreCase(CharSequence str, CharSequence prefix) {
        return StringUtils.startsWithIgnoreCase(str, prefix);
    }

    public static boolean startsWithAny(CharSequence sequence, CharSequence... searchCharSequences) {
        return StringUtils.startsWithAny(sequence, searchCharSequences);
    }

    public static boolean endsWithIgnoreCase(CharSequence str, CharSequence suffix) {
        return StringUtils.endsWithIgnoreCase(str, suffix);
    }

    public static boolean endsWithAny(CharSequence sequence, CharSequence... searchCharSequences) {
        return StringUtils.endsWithAny(sequence, searchCharSequences);
    }

    public static String appendIfMissing(String str, CharSequence suffix) {
        return StringUtils.appendIfMissing(str, suffix);
    }

    public static String appendIfMissing(String str, CharSequence suffix, CharSequence... suffixes) {
        return StringUtils.appendIfMissing(str, suffix, suffixes);
    }

    public static String prependIfMissing(String str, CharSequence prefix) {
        return StringUtils.prependIfMissing(str, prefix);
    }

    public static String prependIfMissing(String str, CharSequence prefix, CharSequence... prefixes) {
        return StringUtils.prependIfMissing(str, prefix, prefixes);
    }

    // ---------- commons-lang3 thin wrappers: remove / strip ----------
    public static String removeStart(String str, String prefix) {
        return StringUtils.removeStart(str, prefix);
    }

    public static String removeEnd(String str, String suffix) {
        return StringUtils.removeEnd(str, suffix);
    }

    public static String removeStartIgnoreCase(String str, String prefix) {
        return StringUtils.removeStartIgnoreCase(str, prefix);
    }

    public static String removeEndIgnoreCase(String str, String suffix) {
        return StringUtils.removeEndIgnoreCase(str, suffix);
    }

    public static String deleteWhitespace(String str) {
        return StringUtils.deleteWhitespace(str);
    }

    public static String stripAccents(String str) {
        return StringUtils.stripAccents(str);
    }

    public static String getDigits(String str) {
        return StringUtils.getDigits(str);
    }

    // ---------- commons-lang3 thin wrappers: replace (literal, case-sensitive unless noted) ----------
    public static String replace(String text, String searchString, String replacement) {
        return StringUtils.replace(text, searchString, replacement);
    }

    public static String replaceIgnoreCase(String text, String searchString, String replacement) {
        return StringUtils.replaceIgnoreCase(text, searchString, replacement);
    }

    public static String replaceChars(String str, char searchChar, char replaceChar) {
        return StringUtils.replaceChars(str, searchChar, replaceChar);
    }

    public static String replaceChars(String str, String searchChars, String replaceChars) {
        return StringUtils.replaceChars(str, searchChars, replaceChars);
    }

    // ---------- commons-lang3 thin wrappers: abbreviate / center ----------
    public static String abbreviate(String str, int maxWidth) {
        return StringUtils.abbreviate(str, maxWidth);
    }

    public static String abbreviate(String str, int offset, int maxWidth) {
        return StringUtils.abbreviate(str, offset, maxWidth);
    }

    public static String abbreviateMiddle(String str, String middle, int maxLength) {
        return StringUtils.abbreviateMiddle(str, middle, maxLength);
    }

    public static String center(String str, int size) {
        return StringUtils.center(str, size);
    }

    public static String center(String str, int size, String padStr) {
        return StringUtils.center(str, size, padStr);
    }

    // ---------- commons-lang3 thin wrappers: misc ----------
    public static String reverse(String str) {
        return StringUtils.reverse(str);
    }

    public static String normalizeSpace(String str) {
        return StringUtils.normalizeSpace(str);
    }

    public static int length(CharSequence cs) {
        return StringUtils.length(cs);
    }

    // ---------- commons-lang3 thin wrappers: character classification ----------
    public static boolean isAlpha(CharSequence cs) {
        return StringUtils.isAlpha(cs);
    }

    public static boolean isAlphanumeric(CharSequence cs) {
        return StringUtils.isAlphanumeric(cs);
    }

    public static boolean isAlphaSpace(CharSequence cs) {
        return StringUtils.isAlphaSpace(cs);
    }

    public static boolean isAlphanumericSpace(CharSequence cs) {
        return StringUtils.isAlphanumericSpace(cs);
    }

    public static boolean isNumericSpace(CharSequence cs) {
        return StringUtils.isNumericSpace(cs);
    }

    public static boolean isAllLowerCase(CharSequence cs) {
        return StringUtils.isAllLowerCase(cs);
    }

    public static boolean isAllUpperCase(CharSequence cs) {
        return StringUtils.isAllUpperCase(cs);
    }

    public static boolean isWhitespace(CharSequence cs) {
        return StringUtils.isWhitespace(cs);
    }

    public static boolean isMixedCase(CharSequence cs) {
        return StringUtils.isMixedCase(cs);
    }

    public static boolean isAsciiPrintable(CharSequence cs) {
        return StringUtils.isAsciiPrintable(cs);
    }

    // ---------- commons-lang3 thin wrappers: transform ----------
    public static String swapCase(String str) {
        return StringUtils.swapCase(str);
    }

    public static String rotate(String str, int shift) {
        return StringUtils.rotate(str, shift);
    }

    public static String chomp(String str) {
        return StringUtils.chomp(str);
    }

    public static String chomp(String str, String separator) {
        return StringUtils.chomp(str, separator);
    }

    public static String chop(String str) {
        return StringUtils.chop(str);
    }

    public static String wrap(String str, char wrapWith) {
        return StringUtils.wrap(str, wrapWith);
    }

    public static String wrap(String str, String wrapWith) {
        return StringUtils.wrap(str, wrapWith);
    }

    public static String wrapIfMissing(String str, char wrapWith) {
        return StringUtils.wrapIfMissing(str, wrapWith);
    }

    public static String wrapIfMissing(String str, String wrapWith) {
        return StringUtils.wrapIfMissing(str, wrapWith);
    }

    public static String unwrap(String str, char wrapWith) {
        return StringUtils.unwrap(str, wrapWith);
    }

    public static String unwrap(String str, String wrapToken) {
        return StringUtils.unwrap(str, wrapToken);
    }

    // ---------- commons-lang3 thin wrappers: search / difference ----------
    public static int ordinalIndexOf(CharSequence str, CharSequence searchStr, int ordinal) {
        return StringUtils.ordinalIndexOf(str, searchStr, ordinal);
    }

    public static int lastOrdinalIndexOf(CharSequence str, CharSequence searchStr, int ordinal) {
        return StringUtils.lastOrdinalIndexOf(str, searchStr, ordinal);
    }

    public static int indexOfAnyBut(CharSequence cs, char... searchChars) {
        return StringUtils.indexOfAnyBut(cs, searchChars);
    }

    public static int indexOfAnyBut(CharSequence cs, CharSequence searchChars) {
        return StringUtils.indexOfAnyBut(cs, searchChars);
    }

    public static int lastIndexOfAny(CharSequence str, CharSequence... searchStrs) {
        return StringUtils.lastIndexOfAny(str, searchStrs);
    }

    public static int indexOfDifference(CharSequence cs1, CharSequence cs2) {
        return StringUtils.indexOfDifference(cs1, cs2);
    }

    public static int indexOfDifference(CharSequence... css) {
        return StringUtils.indexOfDifference(css);
    }

    public static boolean containsAnyIgnoreCase(CharSequence cs, CharSequence... searchCharSequences) {
        return StringUtils.containsAnyIgnoreCase(cs, searchCharSequences);
    }

    public static boolean equalsAny(CharSequence string, CharSequence... searchStrings) {
        return StringUtils.equalsAny(string, searchStrings);
    }

    public static boolean equalsAnyIgnoreCase(CharSequence string, CharSequence... searchStrings) {
        return StringUtils.equalsAnyIgnoreCase(string, searchStrings);
    }

    public static String difference(String str1, String str2) {
        return StringUtils.difference(str1, str2);
    }

    public static String getCommonPrefix(String... strs) {
        return StringUtils.getCommonPrefix(strs);
    }

    public static <T extends CharSequence> T getIfBlank(T str, Supplier<T> defaultSupplier) {
        return StringUtils.getIfBlank(str, defaultSupplier);
    }

    public static <T extends CharSequence> T getIfEmpty(T str, Supplier<T> defaultSupplier) {
        return StringUtils.getIfEmpty(str, defaultSupplier);
    }

    // ---------- commons-lang3 thin wrappers: pad / count / reverse ----------
    public static String leftPad(String str, int size) {
        return StringUtils.leftPad(str, size);
    }

    public static String leftPad(String str, int size, char padChar) {
        return StringUtils.leftPad(str, size, padChar);
    }

    public static String rightPad(String str, int size) {
        return StringUtils.rightPad(str, size);
    }

    public static String rightPad(String str, int size, char padChar) {
        return StringUtils.rightPad(str, size, padChar);
    }

    public static int countMatches(CharSequence str, char ch) {
        return StringUtils.countMatches(str, ch);
    }

    public static String reverseDelimited(String str, char separatorChar) {
        return StringUtils.reverseDelimited(str, separatorChar);
    }

    // ---------- commons-lang3 thin wrappers: split ----------
    public static String[] splitByWholeSeparator(String str, String separator) {
        return StringUtils.splitByWholeSeparator(str, separator);
    }

    public static String[] splitByWholeSeparator(String str, String separator, int max) {
        return StringUtils.splitByWholeSeparator(str, separator, max);
    }

    public static String[] splitByWholeSeparatorPreserveAllTokens(String str, String separator) {
        return StringUtils.splitByWholeSeparatorPreserveAllTokens(str, separator);
    }

    public static String[] splitByWholeSeparatorPreserveAllTokens(String str, String separator, int max) {
        return StringUtils.splitByWholeSeparatorPreserveAllTokens(str, separator, max);
    }

    public static String[] splitByCharacterType(String str) {
        return StringUtils.splitByCharacterType(str);
    }

    public static String[] splitByCharacterTypeCamelCase(String str) {
        return StringUtils.splitByCharacterTypeCamelCase(str);
    }

    // ---------- commons-lang3 thin wrappers: replace ----------
    public static String replaceOnce(String text, String searchString, String replacement) {
        return StringUtils.replaceOnce(text, searchString, replacement);
    }

    public static String replaceOnceIgnoreCase(String text, String searchString, String replacement) {
        return StringUtils.replaceOnceIgnoreCase(text, searchString, replacement);
    }

    public static String replaceEach(String text, String[] searchList, String[] replacementList) {
        return StringUtils.replaceEach(text, searchList, replacementList);
    }

    public static String replaceAll(String text, String regex, String replacement) {
        return StringUtils.replaceAll(text, regex, replacement);
    }

    public static String replaceFirst(String text, String regex, String replacement) {
        return StringUtils.replaceFirst(text, regex, replacement);
    }

    public static String removeAll(String text, String regex) {
        return StringUtils.removeAll(text, regex);
    }

    public static String removeFirst(String text, String regex) {
        return StringUtils.removeFirst(text, regex);
    }

    public static String replaceIgnoreCase(String text, String searchString, String replacement, int max) {
        return StringUtils.replaceIgnoreCase(text, searchString, replacement, max);
    }

    // ---------- commons-lang3 thin wrappers: substring (char index) ----------
    public static String substringBefore(String str, int find) {
        return StringUtils.substringBefore(str, find);
    }

    public static String substringAfter(String str, int find) {
        return StringUtils.substringAfter(str, find);
    }

    public static String substringAfterLast(String str, int find) {
        return StringUtils.substringAfterLast(str, find);
    }

    public static String substringBetween(String str, String tag) {
        return StringUtils.substringBetween(str, tag);
    }

    // ---------- commons-lang3 thin wrappers: BooleanUtils ----------
    // commons also accepts "yes"/"on"/"y"/"t" (case-insensitive), unlike wolf's isTrue which only accepts "true"
    public static boolean toBoolean(String str) {
        return BooleanUtils.toBoolean(str);
    }
}
