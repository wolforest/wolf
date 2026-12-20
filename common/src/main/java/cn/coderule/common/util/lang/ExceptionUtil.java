package cn.coderule.common.util.lang;

import org.apache.commons.lang3.exception.ExceptionUtils;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

public class ExceptionUtil {

    public static String getName(Throwable e) {
        String className = e.getClass().getSimpleName();
        return className.replace("Exception", "");
    }

    public static Throwable getRealException(Throwable throwable) {
        if (throwable instanceof CompletionException
            || throwable instanceof ExecutionException
        ) {
            if (throwable.getCause() != null) {
                throwable = throwable.getCause();
            }
        }
        return throwable;
    }

    public static String getErrorMessage(Throwable t) {
        if (t == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(t.getMessage()).append(". ").append(t.getClass().getSimpleName());

        if (t.getStackTrace().length > 0) {
            sb.append(". ").append(t.getStackTrace()[0]);
        }
        return sb.toString();
    }

    // ---------- commons-lang3 thin wrappers: ExceptionUtils ----------
    public static String getStackTrace(Throwable throwable) {
        return ExceptionUtils.getStackTrace(throwable);
    }

    public static Throwable getRootCause(Throwable throwable) {
        return ExceptionUtils.getRootCause(throwable);
    }

    public static String getRootCauseMessage(Throwable throwable) {
        return ExceptionUtils.getRootCauseMessage(throwable);
    }

    public static String getMessage(Throwable throwable) {
        return ExceptionUtils.getMessage(throwable);
    }

    public static List<Throwable> getThrowableList(Throwable throwable) {
        return ExceptionUtils.getThrowableList(throwable);
    }

    public static int getThrowableCount(Throwable throwable) {
        return ExceptionUtils.getThrowableCount(throwable);
    }

    public static int indexOfThrowable(Throwable throwable, Class<? extends Throwable> clazz) {
        return ExceptionUtils.indexOfThrowable(throwable, clazz);
    }

    public static int indexOfType(Throwable throwable, Class<? extends Throwable> clazz) {
        return ExceptionUtils.indexOfType(throwable, clazz);
    }

    public static <T extends Throwable> T throwableOfThrowable(Throwable throwable, Class<T> clazz) {
        return ExceptionUtils.throwableOfThrowable(throwable, clazz);
    }

    public static <T extends Throwable> T throwableOfType(Throwable throwable, Class<T> clazz) {
        return ExceptionUtils.throwableOfType(throwable, clazz);
    }

    public static void printRootCauseStackTrace(Throwable throwable) {
        ExceptionUtils.printRootCauseStackTrace(throwable);
    }
}
