package cn.coderule.common.arch.sm.builder;

import cn.coderule.common.arch.container.Context;
import cn.coderule.common.arch.sm.model.Action;
import cn.coderule.common.arch.sm.model.Condition;
import cn.coderule.common.arch.sm.model.Event;
import cn.coderule.common.arch.sm.model.State;
import cn.coderule.common.arch.sm.StateMachine;
import cn.coderule.common.arch.sm.model.Transition;

/**
 * com.wolf.common.sm.builder
 *
 * @author Wingle
 * @since 2020/12/2 1:47 上午
 **/
public class TransitionBuilder<S extends State, E extends Event, C extends Context> {
    private final StateMachineBuilder<S, E, C> machineBuilder;

    public TransitionBuilder(StateMachineBuilder<S, E, C> machineBuilder) {
        this.machineBuilder = machineBuilder;
    }

    public TransitionBuilder<S, E, C> source(S state) {
        return this;
    }

    public TransitionBuilder<S, E, C> target(S state) {
        return this;
    }

    public TransitionBuilder<S, E, C> event(E event) {
        return this;
    }

    public TransitionBuilder<S, E, C> when(Condition<S, E, C> condition) {
        return this;
    }

    public TransitionBuilder<S, E, C> perform(Action<S, E, C> action) {
        return this;
    }

    public Transition<S, E, C> buildTransition() {
        return null;
    }

    public TransitionBuilder<S, E, C> addTransition() {
        machineBuilder.addTransition(buildTransition());
        return new TransitionBuilder<>(machineBuilder);
    }

    public StateMachine<S, E, C> build() {
        machineBuilder.addTransition(buildTransition());
        return machineBuilder.build();
    }
}
