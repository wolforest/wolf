package cn.coderule.common.util.lang;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ExceptionUtilTest {

    @Test
    public void exceptionUtilsWrappers() {
        IOException cause = new IOException("io");
        RuntimeException wrapper = new RuntimeException("wrap", cause);

        assertEquals(cause, ExceptionUtil.getRootCause(wrapper));
        // getRootCauseMessage returns "Type: message"
        assertEquals("IOException: io", ExceptionUtil.getRootCauseMessage(wrapper));
        assertTrue(ExceptionUtil.getStackTrace(wrapper).contains("at "));
        assertEquals(2, ExceptionUtil.getThrowableCount(wrapper));
        assertEquals(cause, ExceptionUtil.throwableOfType(wrapper, IOException.class));
        assertEquals(1, ExceptionUtil.indexOfType(wrapper, IOException.class));
        assertNotNull(ExceptionUtil.getMessage(wrapper));
        assertNotNull(ExceptionUtil.getThrowableList(wrapper));
    }

    @Test
    public void nativeHelpers() {
        IOException cause = new IOException("io");
        CompletionException wrapper = new CompletionException(cause);

        assertEquals(cause, ExceptionUtil.getRealException(wrapper));
        assertEquals("IO", ExceptionUtil.getName(cause));
        assertTrue(ExceptionUtil.getErrorMessage(cause).contains("io"));
    }
}
