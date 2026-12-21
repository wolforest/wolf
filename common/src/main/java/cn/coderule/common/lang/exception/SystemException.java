package cn.coderule.common.lang.exception;

import lombok.Getter;

/**
 * SystemException
 *  code < 10000
 */
@Getter
public class SystemException extends BaseException {
    public SystemException() {
        super(500, "system exception");
    }

    public SystemException(String message) {
        super(500, message);
    }

    public SystemException(long code, String message) {
        super(code, message);
    }

    public SystemException(String message, Throwable cause) {
        super(500, message, cause);
    }

    public SystemException(long code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
