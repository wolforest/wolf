package cn.coderule.common.util.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class DesensitizeUtilTest {

    @Test
    public void mobilePhoneKeepsHeadAndTail() {
        assertEquals("138****5678", DesensitizeUtil.mobilePhone("13812345678"));
        assertEquals("123", DesensitizeUtil.mobilePhone("123"), "short input comes back unchanged");
        assertEquals("", DesensitizeUtil.mobilePhone(null), "null comes back as an empty string");
    }

    @Test
    public void idCardNumKeepsTheRequestedDigits() {
        assertEquals("110101********1234", DesensitizeUtil.idCardNum("110101199003071234", 6, 4));
    }

    @Test
    public void chineseNameKeepsTheSurname() {
        assertEquals("张**", DesensitizeUtil.chineseName("张三丰"));
        assertEquals("张*", DesensitizeUtil.chineseName("张三"));
    }

    @Test
    public void bankCardAndFixedPhone() {
        assertEquals("6222 **** **** **** 123", DesensitizeUtil.bankCard("6222021234567890123"));
        assertEquals("010-*****67", DesensitizeUtil.fixedPhone("010-1234567"));
    }

    @Test
    public void addressMasksTheTail() {
        assertEquals("北京市海淀区西**", DesensitizeUtil.address("北京市海淀区西二旗", 2));
    }

    @Test
    public void passwordIsEightAsterisks() {
        assertEquals("********", DesensitizeUtil.password("abc12345"));
    }
}
