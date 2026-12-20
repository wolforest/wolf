package cn.coderule.common.arch.pattern.strategy;

public interface Strategy<T extends StrategyContext> {

    void execute(T context);
}
