package cn.coderule.common.util.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class CreditCodeUtilTest {

    // 18-digit code with a valid checksum
    private static final String VALID_CODE = "91110000600037341L";

    @Test
    public void validCodePassesAndBrokenCodeFails() {
        assertTrue(CreditCodeUtil.isCreditCode(VALID_CODE));
        assertFalse(CreditCodeUtil.isCreditCode("91110000600037341M"), "a wrong check character fails");
        assertFalse(CreditCodeUtil.isCreditCode("not-a-code"));
        assertFalse(CreditCodeUtil.isCreditCode(""));
    }
}
