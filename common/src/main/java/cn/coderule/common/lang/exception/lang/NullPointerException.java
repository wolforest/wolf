package cn.coderule.common.lang.exception.lang;

import cn.coderule.common.lang.exception.SystemException;

/**
 * com.wolf.common.lang.exception.lang
 *
 * @author Wingle
 * @since 2021/11/7 下午10:13
 **/
public class NullPointerException extends SystemException {
    private static final String DEFAULT_MESSAGE = "NullPointerException";

    public NullPointerException() {
        super(500, DEFAULT_MESSAGE);
    }

    public NullPointerException(String className) {
        super(500, "NullPointerException: " + className);
    }

    public NullPointerException(String className, Throwable cause) {
        super(500, "NullPointerException: " + className, cause);
    }
}
