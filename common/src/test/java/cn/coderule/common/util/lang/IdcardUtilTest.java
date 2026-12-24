package cn.coderule.common.util.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class IdcardUtilTest {

    // checksum-valid mainland ids: the 17th digit carries the gender (odd male, even female)
    private static final String FEMALE_ID = "110101199003071006";
    private static final String MALE_ID = "110101199003071014";

    @Test
    public void validIdPassesAndTamperedIdFails() {
        assertTrue(IdcardUtil.isValidCard(FEMALE_ID));
        assertTrue(IdcardUtil.isValidCard(MALE_ID));
        assertFalse(IdcardUtil.isValidCard("110101199003071234"), "checksum does not match");
        assertFalse(IdcardUtil.isValidCard("abc"));
    }

    @Test
    public void fieldsAreReadable() {
        assertEquals("19900307", IdcardUtil.getBirth(MALE_ID));
        assertEquals(0, IdcardUtil.getGenderByIdCard(FEMALE_ID));
        assertEquals(1, IdcardUtil.getGenderByIdCard(MALE_ID));
        assertEquals("北京", IdcardUtil.getProvinceByIdCard(MALE_ID));
    }
}
