package cn.coderule.common.util.lang.system;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.apache.commons.exec.CommandLine;
import org.apache.commons.exec.DefaultExecutor;
import org.apache.commons.exec.ExecuteWatchdog;
import org.apache.commons.exec.Executor;
import org.apache.commons.exec.PumpStreamHandler;

/**
 * Process execution, JVM memory and shutdown hooks. The PID and the processor count live in
 * {@link SystemUtil}.
 *
 * <p>The exec methods take the command and its arguments as separate strings, never one shell
 * line, and read the output in the platform charset with stderr merged into stdout. A failure,
 * a process that does not finish in time included, throws the project's
 * {@link cn.coderule.common.lang.exception.lang.IOException}.
 */
public class RuntimeUtil {

    // ---------- JDK ----------
    /** the -Xmx ceiling */
    public static long getMaxMemory() {
        return Runtime.getRuntime().maxMemory();
    }

    /** the heap currently claimed from the OS */
    public static long getTotalMemory() {
        return Runtime.getRuntime().totalMemory();
    }

    /** the free part of the claimed heap */
    public static long getFreeMemory() {
        return Runtime.getRuntime().freeMemory();
    }

    /** max - total + free: what the JVM can still allocate */
    public static long getUsableMemory() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
    }

    public static void addShutdownHook(Runnable hook) {
        Runtime.getRuntime().addShutdownHook(new Thread(hook));
    }

    // ---------- JDK ProcessBuilder ----------
    /** stderr is merged into stdout; the caller reads the output of the returned process */
    public static Process exec(String... cmds) {
        try {
            return new ProcessBuilder(command(cmds)).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new cn.coderule.common.lang.exception.lang.IOException(e.getMessage(), e);
        }
    }

    // ---------- commons-exec thin wrappers: pumping the output while the process runs ----------
    /**
     * Waits for the process and returns its output, whatever the exit value. The output is read
     * while the process runs, so a large one never blocks it.
     */
    public static String execForStr(String... cmds) {
        return toString(execute(null, cmds));
    }

    /** the output of {@link #execForStr(String...)} as lines */
    public static List<String> execForLines(String... cmds) {
        return toLines(execute(null, cmds));
    }

    /**
     * @param timeout how long the process may run before it is destroyed
     * @throws cn.coderule.common.lang.exception.lang.IOException when the process is still
     *     running when the timeout passes
     */
    public static String execForStr(Duration timeout, String... cmds) {
        return toString(execute(timeout, cmds));
    }

    /** the output of {@link #execForStr(Duration, String...)} as lines */
    public static List<String> execForLines(Duration timeout, String... cmds) {
        return toLines(execute(timeout, cmds));
    }

    private static byte[] execute(Duration timeout, String... cmds) {
        String[] command = command(cmds);
        if (timeout != null && (timeout.isZero() || timeout.isNegative())) {
            throw new IllegalArgumentException("timeout must be positive: " + timeout);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PumpStreamHandler streams = new PumpStreamHandler(out);
        DefaultExecutor executor = new DefaultExecutor();
        // the caller reads the output, so the exit value is not worth an exception
        executor.setExitValues(null);
        executor.setStreamHandler(streams);
        ExecuteWatchdog watchdog = null;
        if (timeout != null) {
            watchdog = new ExecuteWatchdog(timeout.toMillis());
            executor.setWatchdog(watchdog);
            // a grandchild holding the output pipe must not hold the caller past the deadline
            streams.setStopTimeout(timeout);
        }

        IOException failure = null;
        int exitValue = Executor.INVALID_EXITVALUE;
        try {
            // the quoting of commons-exec would wrap an argument with spaces in quotes, which the process then reads
            exitValue = executor.execute(
                new CommandLine(command[0]).addArguments(Arrays.copyOfRange(command, 1, command.length), false));
        } catch (IOException e) {
            failure = e;
        }

        String display = String.join(" ", command);
        // the watchdog destroys the process and lets execute return, so the timeout is told apart here
        if (watchdog != null && watchdog.killedProcess()) {
            throw new cn.coderule.common.lang.exception.lang.IOException(
                "Process timed out after " + timeout + ": " + display, failure);
        }
        if (failure != null) {
            throw new cn.coderule.common.lang.exception.lang.IOException(failure.getMessage(), failure);
        }
        if (exitValue == Executor.INVALID_EXITVALUE) {
            // the wait was interrupted: commons-exec destroyed the process and cleared the flag
            Thread.currentThread().interrupt();
            throw new cn.coderule.common.lang.exception.lang.IOException("Wait for the process was interrupted: " + display);
        }
        return out.toByteArray();
    }

    private static String[] command(String... cmds) {
        if (cmds == null || cmds.length == 0) {
            throw new IllegalArgumentException("cmds must not be empty");
        }
        for (String cmd : cmds) {
            Objects.requireNonNull(cmd, "cmd must not be null");
        }
        return cmds.clone();
    }

    private static String toString(byte[] out) {
        return new String(out, Charset.defaultCharset());
    }

    private static List<String> toLines(byte[] out) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(out), Charset.defaultCharset()));
        return reader.lines().toList();
    }
}
