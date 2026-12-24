package cn.coderule.common.arch.pattern.strategy;

public interface Strategy<C> {

    void execute(C context);
}
