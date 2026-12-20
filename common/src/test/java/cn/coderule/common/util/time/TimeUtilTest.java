package cn.coderule.common.util.time;

import cn.coderule.common.util.lang.time.TimeUtil;
import org.junit.jupiter.api.Test;

import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * com.wolf.common.util
 *
 * @author Wingle
 * @since 2026/12/15
 **/
public class TimeUtilTest {

    @Test
    public void formatDuration() {
        assertEquals("01:01:01.000", TimeUtil.formatDurationHMS(
            TimeUtil.MILLIS_PER_HOUR + TimeUtil.MILLIS_PER_MINUTE + TimeUtil.MILLIS_PER_SECOND));
        assertEquals("1 second", TimeUtil.formatDurationWords(TimeUtil.MILLIS_PER_SECOND, true, true));
        assertEquals("01:01", TimeUtil.formatDuration(TimeUtil.MILLIS_PER_HOUR + TimeUtil.MILLIS_PER_MINUTE, "HH:mm"));
    }

    @Test
    public void durationWrappers() {
        assertEquals("1:01:01", TimeUtil.formatDuration(
            TimeUtil.MILLIS_PER_HOUR + TimeUtil.MILLIS_PER_MINUTE + TimeUtil.MILLIS_PER_SECOND, "H:mm:ss", true));
        assertEquals("yyyy-MM-dd", TimeUtil.ISO_DATE);
        // pattern units accumulate the whole span: 62 seconds -> "62"
        assertEquals("62", TimeUtil.formatPeriod(0, 62 * TimeUtil.MILLIS_PER_SECOND, "s"));
        assertNotNull(TimeUtil.formatPeriod(0, 61000, "s", true, TimeZone.getTimeZone("UTC")));
        assertTrue(TimeUtil.SMTP_DATETIME.contains("HH:mm"));
    }
}
