package cn.coderule.framework.layer.service.task.retry;

import java.time.LocalDateTime;

/**
 * com.wolf.framework.layer.task.retry
 *
 * @author Wingle
 * @since 2020/11/6 10:53 上午
 **/
public interface Retryable {
    default String getStrategy() {
        return null;
    }

    default int getRetryTimes() {
        return -1;
    }

    default LocalDateTime getLastRetryTime() {
        return null;
    }

    void retry();

    void changeStrategy(String strategy);
}
