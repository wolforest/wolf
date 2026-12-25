package cn.coderule.common.arch.sm;

import cn.coderule.common.arch.container.Context;
import cn.coderule.common.arch.sm.model.Action;
import cn.coderule.common.arch.sm.model.Condition;
import cn.coderule.common.arch.sm.model.Event;
import cn.coderule.common.arch.sm.model.State;
import cn.coderule.common.arch.sm.model.Transition;
import cn.coderule.common.arch.sm.model.Visitor;

import java.util.Set;

/**
 * com.wolf.common.sm
 *
 * @author Wingle
 * @since 2020/12/2 9:29 上午
 **/
public interface StateMachine<S extends State, E extends Event, C extends Context> {
    S getRootState();

    Set<Transition<S, E, C>> getTransitions(S state);

    Set<Transition<S, E, C>> getTransitions(int code);

    StateMachine<S, E, C> addTransition(Transition<S, E, C> transition);

    S transit(S source, E event, C context);

    void accept(Visitor<StateMachine<S, E, C>> visitor);
}
