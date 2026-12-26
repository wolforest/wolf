package cn.coderule.common.util.lang.system;

import cn.coderule.common.lang.exception.lang.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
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
    public void execTakesTheArgumentsAsTheyAre() {
        // a quoted argument stays one argument, it is not split or handed to a shell
        assertEquals("a b c", RuntimeUtil.execForStr("echo", "a b", "c").trim());
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrMergesStderrIntoStdout() {
        String out = RuntimeUtil.execForStr("sh", "-c", "echo out; echo err 1>&2");

        assertTrue(out.contains("out"), out);
        assertTrue(out.contains("err"), out);
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrReturnsTheOutputWhateverTheExitValue() {
        assertEquals("done", RuntimeUtil.execForStr("sh", "-c", "echo done; exit 3").trim());
        assertEquals(List.of("first", "second"), RuntimeUtil.execForLines("sh", "-c", "printf 'first\\nsecond\\n'"));
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrReadsLargeOutputOnBothStreams() {
        String out = RuntimeUtil.execForStr("sh", "-c", "seq 1 20000; seq 1 20000 1>&2");

        assertEquals(40000, out.lines().count(), "neither pipe fills up and blocks the process");
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrStopsAtTheTimeout() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            IOException e = assertThrows(IOException.class, () -> RuntimeUtil.execForStr(Duration.ofSeconds(1), "sleep", "60"));

            assertTrue(e.getMessage().contains("timed out"), e.getMessage());
            assertTrue(RuntimeUtil.execForLines(Duration.ofSeconds(10), "echo", "wolf").contains("wolf"), "a command finishing in time is fine");
        });
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrStopsAtTheTimeoutWhenAGrandchildHoldsTheOutputPipe() {
        // sh is destroyed, the sleep it started is not and keeps the pipe open
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            IOException e = assertThrows(
                IOException.class,
                () -> RuntimeUtil.execForStr(Duration.ofSeconds(1), "sh", "-c", "echo started; sleep 60")
            );

            assertTrue(e.getMessage().contains("timed out"), e.getMessage());
        });
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    public void execForStrKeepsTheInterruptFlagWhenTheWaitIsInterrupted() throws Exception {
        AtomicBoolean interruptedAfter = new AtomicBoolean();
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try {
                RuntimeUtil.execForStr("sleep", "60");
            } catch (Throwable t) {
                thrown.set(t);
            }
            interruptedAfter.set(Thread.currentThread().isInterrupted());
        });
        worker.start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (worker.getState() != Thread.State.WAITING && worker.getState() != Thread.State.TIMED_WAITING
            && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }

        worker.interrupt();
        worker.join(TimeUnit.SECONDS.toMillis(10));

        assertFalse(worker.isAlive(), "the process is destroyed and the call returns");
        assertTrue(interruptedAfter.get(), "the interrupt flag is handed back to the caller");
        assertInstanceOf(IOException.class, thrown.get());
    }

    @Test
    public void execFailuresThrowTheProjectIOException() {
        assertThrows(IOException.class, () -> RuntimeUtil.execForStr("wolf-no-such-command"));
        assertThrows(IOException.class, () -> RuntimeUtil.execForStr(Duration.ofSeconds(1), "wolf-no-such-command"));
        assertThrows(IOException.class, () -> RuntimeUtil.exec("wolf-no-such-command"));
    }

    @Test
    public void execRejectsEmptyAndNegativeInput() {
        assertThrows(IllegalArgumentException.class, () -> RuntimeUtil.execForStr());
        assertThrows(IllegalArgumentException.class, RuntimeUtil::exec);
        assertThrows(IllegalArgumentException.class, () -> RuntimeUtil.execForStr(Duration.ZERO, "echo", "wolf"));
        assertThrows(IllegalArgumentException.class, () -> RuntimeUtil.execForLines(Duration.ofSeconds(-1), "echo"));
        assertThrows(NullPointerException.class, () -> RuntimeUtil.exec("echo", null));
    }

    @Test
    public void shutdownHookRegistrationDoesNotThrow() {
        assertDoesNotThrow(() -> RuntimeUtil.addShutdownHook(() -> { }));
    }
}
