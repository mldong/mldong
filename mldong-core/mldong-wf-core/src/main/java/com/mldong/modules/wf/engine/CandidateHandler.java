package com.mldong.modules.wf.engine;

import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.entity.Candidate;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.List;

/**
 *
 * 候选人处理接口
 * @author mldong
 * @date 2023/6/26
 */
public interface CandidateHandler {
    /**
     * 根据任务模型参数获取候选人信息
     * @param model
     * @return
     */
    List<Candidate> handle(TaskModel model);

    /**
     * 带执行上下文的候选人解析。旧自定义处理类只需实现 {@link #handle(TaskModel)}。
     */
    default List<Candidate> handle(TaskModel model, Execution execution) {
        return handle(model);
    }

    default String getMessage() {
        return this.getClass().getSimpleName();
    }

    default int getOrder() {
        return Integer.MIN_VALUE;
    }
}
