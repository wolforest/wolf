package cn.coderule.common.arch.service;

public interface Transaction {
    void begin() throws Exception;
    void commit() throws Exception;
    void rollback();
}
