package cn.coderule.common.util.lang.time;

import org.apache.commons.lang3.time.DateFormatUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.apache.commons.lang3.time.DurationFormatUtils;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * com.wolf.common.util
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public class TimeUtil {
    public static final long MILLIS_PER_SECOND = DateUtils.MILLIS_PER_SECOND;
    public static final long MILLIS_PER_MINUTE = DateUtils.MILLIS_PER_MINUTE;
    public static final long MILLIS_PER_HOUR = DateUtils.MILLIS_PER_HOUR;
    public static final long MILLIS_PER_DAY = DateUtils.MILLIS_PER_DAY;

    // ISO 8601 patterns (re-exported from DateFormatUtils' cached formatters)
    public static final String ISO_DATETIME = DateFormatUtils.ISO_DATETIME_FORMAT.getPattern();
    public static final String ISO_DATETIME_TIME_ZONE = DateFormatUtils.ISO_DATETIME_TIME_ZONE_FORMAT.getPattern();
    public static final String ISO_DATE = DateFormatUtils.ISO_DATE_FORMAT.getPattern();
    public static final String ISO_DATE_TIME_ZONE = DateFormatUtils.ISO_DATE_TIME_ZONE_FORMAT.getPattern();
    public static final String ISO_TIME = DateFormatUtils.ISO_TIME_FORMAT.getPattern();
    public static final String ISO_TIME_TIME_ZONE = DateFormatUtils.ISO_TIME_TIME_ZONE_FORMAT.getPattern();
    public static final String ISO_TIME_NO_T = DateFormatUtils.ISO_TIME_NO_T_FORMAT.getPattern();
    public static final String ISO_TIME_NO_T_TIME_ZONE = DateFormatUtils.ISO_TIME_NO_T_TIME_ZONE_FORMAT.getPattern();
    public static final String SMTP_DATETIME = DateFormatUtils.SMTP_DATETIME_FORMAT.getPattern();

    // ---------- commons-lang3 thin wrappers: DurationFormatUtils ----------
    public static String formatDuration(long durationMillis, String format) {
        return DurationFormatUtils.formatDuration(durationMillis, format);
    }

    public static String formatDurationHMS(long durationMillis) {
        return DurationFormatUtils.formatDurationHMS(durationMillis);
    }

    public static String formatDurationISO(long durationMillis) {
        return DurationFormatUtils.formatDurationISO(durationMillis);
    }

    public static String formatDurationWords(long durationMillis, boolean suppressLeadingZeroElements, boolean suppressTrailingZeroElements) {
        return DurationFormatUtils.formatDurationWords(durationMillis, suppressLeadingZeroElements, suppressTrailingZeroElements);
    }

    public static String formatPeriod(long durationStart, long durationEnd, String format) {
        return DurationFormatUtils.formatPeriod(durationStart, durationEnd, format);
    }

    public static String formatPeriodISO(long durationStart, long durationEnd) {
        return DurationFormatUtils.formatPeriodISO(durationStart, durationEnd);
    }

    public static String format(Date date, String pattern) {
        return DateFormatUtils.format(date, pattern);
    }

    public static String formatUTC(Date date, String pattern) {
        return DateFormatUtils.formatUTC(date, pattern);
    }

    // ---------- commons-lang3 thin wrappers: DurationFormatUtils (more overloads) ----------
    public static String formatDuration(long durationMillis, String format, boolean padWithZeros) {
        return DurationFormatUtils.formatDuration(durationMillis, format, padWithZeros);
    }

    public static String formatPeriod(long durationStart, long durationEnd, String format, boolean padWithZeros, TimeZone timeZone) {
        return DurationFormatUtils.formatPeriod(durationStart, durationEnd, format, padWithZeros, timeZone);
    }

    // ---------- commons-lang3 thin wrappers: DateFormatUtils (more overloads) ----------
    public static String format(long millis, String pattern) {
        return DateFormatUtils.format(millis, pattern);
    }

    public static String format(long millis, String pattern, TimeZone timeZone) {
        return DateFormatUtils.format(millis, pattern, timeZone);
    }

    public static String format(Calendar calendar, String pattern) {
        return DateFormatUtils.format(calendar, pattern);
    }

    public static String format(Calendar calendar, String pattern, TimeZone timeZone) {
        return DateFormatUtils.format(calendar, pattern, timeZone);
    }
}
