package cn.coderule.common.util.io.stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Closeable;
import java.io.IOException;
import org.junit.jupiter.api.Test;

public class CloseUtilTest {

    @Test
    public void closeQuietlyClosesEveryOneAndSwallowsFailures() {
        CloseTracking a = new CloseTracking("a");
        CloseTracking b = new CloseTracking("b");
        b.failOnClose = true;

        CloseUtil.closeQuietly(a, b, null);

        assertTrue(a.closed);
        assertTrue(b.closed, "a failing closeable does not stop the next one");
    }

    @Test
    public void closeQuietlyToleratesNothingToClose() {
        assertDoesNotThrow(() -> CloseUtil.closeQuietly());
        assertDoesNotThrow(() -> CloseUtil.closeQuietly((Closeable) null));
    }

    @Test
    public void closeClosesEveryOneAndCollectsTheFailures() {
        CloseTracking a = new CloseTracking("a");
        a.failOnClose = true;
        CloseTracking b = new CloseTracking("b");
        b.failOnClose = true;
        CloseTracking c = new CloseTracking("c");

        IOException e = assertThrows(IOException.class, () -> CloseUtil.close(a, b, c));

        assertTrue(c.closed, "every closeable is closed even when earlier ones failed");
        assertTrue(e.getMessage().contains("boom a"), "every failure is reported: " + e.getMessage());
        assertTrue(e.getMessage().contains("boom b"), "every failure is reported: " + e.getMessage());
    }

    @Test
    public void closeIsQuietWhenNothingFails() {
        CloseTracking a = new CloseTracking("a");

        assertDoesNotThrow(() -> CloseUtil.close(a, null));
        assertTrue(a.closed);
    }

    private static class CloseTracking implements Closeable {
        private final String name;
        private boolean failOnClose;
        private boolean closed;

        CloseTracking(String name) {
            this.name = name;
        }

        @Override
        public void close() throws IOException {
            closed = true;
            if (failOnClose) {
                throw new IOException("boom " + name);
            }
        }
    }
}
