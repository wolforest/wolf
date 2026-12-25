package cn.coderule.common.util.lang.system;

import java.util.List;

/**
 * Process execution, JVM memory and shutdown hooks. The PID and the processor count live in
 * {@link SystemUtil}.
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

    // ---------- hutool fallback: no guava/commons equivalent for process execution ----------
    /** the command and its arguments as separate strings, never one shell line */
    public static Process exec(String... cmds) {
        return cn.hutool.core.util.RuntimeUtil.exec(cmds);
    }

    /** stdout as a string in the platform charset */
    public static String execForStr(String... cmds) {
        return cn.hutool.core.util.RuntimeUtil.execForStr(cmds);
    }

    /** stdout as lines in the platform charset */
    public static List<String> execForLines(String... cmds) {
        return cn.hutool.core.util.RuntimeUtil.execForLines(cmds);
    }
}
