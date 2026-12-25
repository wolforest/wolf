package cn.coderule.common.arch.sm.demo;

import cn.coderule.common.arch.container.Context;
import cn.coderule.common.arch.sm.impl.DefaultStateMachine;
import cn.coderule.common.arch.sm.model.Event;
import cn.coderule.common.arch.sm.model.State;
import cn.coderule.common.arch.sm.StateMachine;

/**
 * com.wolf.common.sm.demo.machine
 *
 * @author Wingle
 * @since 2020/12/2 9:53 上午
 **/
public class Style {
    /**
     * embed stateMachine application
     */
    public void simpleStateMachine() {
        StateMachine<State, Event, Context> stateMachine = DefaultStateMachine.builder()
                .source(null).target(null).event(null)
                .source(null).target(null).event(null)

                .build();
    }

    /**
     * stateMachine centered application
     * store the event into MQ to distribute system
     */
    public void stateMachineWithAction() {
        StateMachine<State, Event, Context> stateMachine = DefaultStateMachine.builder()
                .addTransition()
                .source(null).target(null).event(null)
                .when(null).perform(null)
                .when(null).perform(null)

                .addTransition()
                .source(null).target(null).event(null)
                .when(null).perform(null)
                .when(null).perform(null)

                .build();
    }
}
