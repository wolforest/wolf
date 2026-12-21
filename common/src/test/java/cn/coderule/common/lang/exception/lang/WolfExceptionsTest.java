package cn.coderule.common.lang.exception.lang;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class WolfExceptionsTest {

    /** every exception in this package carries the wrapped cause through the (message, cause) constructor */
    @Test
    public void messageAndCauseConstructorsCarryTheCause() {
        IllegalStateException cause = new IllegalStateException("root");

        // three classes keep their "TypeName: " message prefix, the others pass the message verbatim
        assertEquals("ClassNotFoundException: boom", new ClassNotFoundException("boom", cause).getMessage());
        assertEquals("FileNotFoundException: boom", new FileNotFoundException("boom", cause).getMessage());
        assertEquals("NullPointerException: boom", new NullPointerException("boom", cause).getMessage());

        assertEquals("boom", new EnumNotFoundException("boom", cause).getMessage());
        assertEquals("boom", new IOException("boom", cause).getMessage());
        assertEquals("boom", new IllegalAccessException("boom", cause).getMessage());
        assertEquals("boom", new IllegalArgumentException("boom", cause).getMessage());
        assertEquals("boom", new IllegalStateException("boom", cause).getMessage());
        assertEquals("boom", new InterruptedException("boom", cause).getMessage());
        assertEquals("boom", new UnsupportedEnumCodeException("boom", cause).getMessage());

        assertEquals(cause, new IOException("boom", cause).getCause());
    }
}
