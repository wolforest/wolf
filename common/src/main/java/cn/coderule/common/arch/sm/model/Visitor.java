package cn.coderule.common.arch.sm.model;

/**
 * com.wolf.common.sm
 *
 * @author Wingle
 * @since 2020/12/2 12:02 下午
 **/
public interface Visitor<T> {
    void visit(T visitable);
}
