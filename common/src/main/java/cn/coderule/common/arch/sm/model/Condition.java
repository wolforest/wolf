package cn.coderule.common.arch.sm.model;

import cn.coderule.common.arch.container.Context;

/**
 * com.wolf.common.sm
 *
 * @author Wingle
 * @since 2020/11/30 1:06 上午
 **/
public interface Condition<S extends State, E extends Event, C extends Context> {
    boolean isSatisfied(C context);
}
