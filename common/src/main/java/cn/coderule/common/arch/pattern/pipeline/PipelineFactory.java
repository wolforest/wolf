package cn.coderule.common.arch.pattern.pipeline;

public interface PipelineFactory<T extends PipelineContext> {

    Pipeline<T> initPipeline();
}
