package cn.coderule.common.lang.exception.server;

import cn.coderule.common.lang.exception.BusinessException;

/**
 * @author Wingle
 * @since 2021/11/7 下午10:13
 **/
public class IllegalConfigException extends BusinessException {
    private static final String DEFAULT_MESSAGE = "IllegalConfigException";

    public IllegalConfigException() {
        super(500, DEFAULT_MESSAGE);
    }

    public IllegalConfigException(String message) {
        super(500, message);
    }

    public IllegalConfigException(String message, Throwable cause) {
        super(500, message, cause);
    }
}
