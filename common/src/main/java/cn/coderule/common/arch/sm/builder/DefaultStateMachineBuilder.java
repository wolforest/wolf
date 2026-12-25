package cn.coderule.common.arch.sm.builder;

import cn.coderule.common.arch.container.Context;
import cn.coderule.common.arch.sm.model.Event;
import cn.coderule.common.arch.sm.model.State;
import cn.coderule.common.arch.sm.StateMachine;
import cn.coderule.common.arch.sm.model.Transition;
import cn.coderule.common.arch.sm.impl.DefaultStateMachine;

/**
 * com.wolf.common.sm.builder
 *
 * @author Wingle
 * @since 2020/12/2 9:46 上午
 **/
public class DefaultStateMachineBuilder<S extends State, E extends Event, C extends Context> implements StateMachineBuilder<S, E, C> {

    public TransitionBuilder<S, E, C> addTransition() {
        return new TransitionBuilder<>(this);
    }

    @Override
    public TransitionBuilder<S, E, C> source(S state) {
        return new TransitionBuilder<>(this);
    }

    @Override
    public TransitionBuilder<S, E, C> target(S state) {
        return new TransitionBuilder<>(this);
    }

    @Override
    public TransitionBuilder<S, E, C> event(E event) {
        return new TransitionBuilder<>(this);
    }

    @Override
    public void addTransition(Transition<S, E, C> transition) {

    }

    public StateMachine<S, E, C> build() {
        return new DefaultStateMachine<>();
    }
}
