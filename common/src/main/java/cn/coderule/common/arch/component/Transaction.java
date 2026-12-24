package cn.coderule.common.arch.component;

public interface Transaction {
    void begin() throws Exception;
    void commit() throws Exception;
    void rollback();
}
