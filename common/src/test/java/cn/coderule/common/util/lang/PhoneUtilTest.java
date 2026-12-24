package cn.coderule.common.util.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class PhoneUtilTest {

    @Test
    public void mobileNumbers() {
        assertTrue(PhoneUtil.isMobile("13812345678"));
        assertFalse(PhoneUtil.isMobile("1381234567"), "10 digits is not a mobile number");
        assertFalse(PhoneUtil.isMobile("12345678901"), "12x is not a mobile segment");
        assertFalse(PhoneUtil.isMobile(""));
        assertFalse(PhoneUtil.isMobile(null));
    }

    @Test
    public void telNumbers() {
        assertTrue(PhoneUtil.isTel("010-1234567"));
        assertFalse(PhoneUtil.isTel("13812345678"));
    }

    @Test
    public void phoneAcceptsBoth() {
        assertTrue(PhoneUtil.isPhone("13812345678"));
        assertTrue(PhoneUtil.isPhone("010-1234567"));
        assertFalse(PhoneUtil.isPhone("abc"));
    }
}
