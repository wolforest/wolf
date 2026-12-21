package cn.coderule.common.lang.exception.lang;

import cn.coderule.common.lang.exception.SystemException;

/**
 * com.wolf.common.lang.exception.lang
 *
 * @author Wingle
 * @since 2021/11/7 下午10:13
 **/
public class ClassNotFoundException extends SystemException {
    private static final String DEFAULT_MESSAGE = "ClassNotFoundException";

    public ClassNotFoundException() {
        super(500, DEFAULT_MESSAGE);
    }

    public ClassNotFoundException(String className) {
        super(500, "ClassNotFoundException: " + className);
    }

    public ClassNotFoundException(String className, Throwable cause) {
        super(500, "ClassNotFoundException: " + className, cause);
    }
}
