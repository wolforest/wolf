package cn.coderule.common.util.lang.time;

import org.apache.commons.lang3.time.DateFormatUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.apache.commons.lang3.time.DurationFormatUtils;

import java.util.Date;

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
}
