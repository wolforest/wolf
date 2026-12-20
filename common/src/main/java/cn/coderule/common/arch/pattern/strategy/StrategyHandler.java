package cn.coderule.common.arch.pattern.strategy;

public interface StrategyHandler<T extends StrategyContext> {

    void chooseStrategy(T context);

    void execute(T context);
}
