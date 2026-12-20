package cn.coderule.common.arch.pattern.pipeline;

import cn.coderule.common.arch.container.Context;

public interface PipelineContext extends Context {

    boolean isTerminate();

    void terminate();
}
