package cn.coderule.common.arch.pattern.pipeline;

import cn.coderule.common.arch.pattern.factory.Factory;

public interface PipelineFactory<T extends PipelineContext> extends Factory {

    Pipeline<T> initPipeline();
}
