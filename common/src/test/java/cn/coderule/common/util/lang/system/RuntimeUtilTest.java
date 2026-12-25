package cn.coderule.common.util.lang.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RuntimeUtilTest {

    @Test
    public void memoryFiguresAreConsistent() {
        assertTrue(RuntimeUtil.getMaxMemory() > 0);
        assertTrue(RuntimeUtil.getTotalMemory() > 0);
        assertTrue(RuntimeUtil.getFreeMemory() >= 0);

        long usable = RuntimeUtil.getUsableMemory();
        assertTrue(usable > 0);
        assertTrue(usable <= RuntimeUtil.getMaxMemory(), "usable memory never exceeds the ceiling");
    }

    @Test
    public void execReadsTheCommandOutput() {
        assertEquals("wolf", RuntimeUtil.execForStr("echo", "wolf").trim());
        assertTrue(RuntimeUtil.execForLines("echo", "wolf").contains("wolf"));

        Process process = RuntimeUtil.exec("echo", "wolf");
        assertNotNull(process);
        process.destroy();
    }

    @Test
    public void shutdownHookRegistrationDoesNotThrow() {
        assertDoesNotThrow(() -> RuntimeUtil.addShutdownHook(() -> { }));
    }
}
