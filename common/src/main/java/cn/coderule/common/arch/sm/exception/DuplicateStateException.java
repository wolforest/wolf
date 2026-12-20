package cn.coderule.common.arch.sm.exception;

import cn.coderule.common.lang.exception.SystemException;
import cn.coderule.common.lang.type.string.Str;

/**
 * com.wolf.common.sm
 *
 * @author Wingle
 * @since 2019/12/16 11:15 下午
 **/
public class DuplicateStateException extends SystemException {
    public DuplicateStateException(String source, String target, String event) {
        super(1100, "Duplicate State Map Found:"
            + "{ source: " + source
            + "; target: " + target
            + "; event: "  + event
            + "}"
        );
    }
}
