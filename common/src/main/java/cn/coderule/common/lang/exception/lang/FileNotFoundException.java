package cn.coderule.common.lang.exception.lang;

import cn.coderule.common.lang.exception.SystemException;

public class FileNotFoundException extends SystemException {
    private static final String DEFAULT_MESSAGE = "FileNotFoundException";

    public FileNotFoundException() {
        super(500, DEFAULT_MESSAGE);
    }

    public FileNotFoundException(String className) {
        super(500, "FileNotFoundException: " + className);
    }

    public FileNotFoundException(String className, Throwable cause) {
        super(500, "FileNotFoundException: " + className, cause);
    }
}
