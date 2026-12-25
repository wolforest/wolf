package cn.coderule.common.arch.sm.impl;

import cn.coderule.common.arch.container.Context;
import cn.coderule.common.arch.sm.model.Event;
import cn.coderule.common.arch.sm.model.State;
import cn.coderule.common.arch.sm.model.Transition;

import java.util.Map;

/**
 * com.wolf.common.sm.impl
 *
 * @author Wingle
 * @since 2020/12/2 1:14 上午
 **/
public class TransitionMap<S extends State, E extends Event, C extends Context> {
    private Map<Integer, Map<String, Transition<S, E, C>>> map;

    public Transition<S, E, C> get(S from, E event) {
        return null;
    }

    public Transition<S, E, C> put(S from, S to, S event) {
        return null;
    }

}
