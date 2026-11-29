package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.TaskActorSupport;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.util.Collections;
import java.util.List;

/**
 * 与下一节点办理人一致候选人。
 *
 * <p>只复用默认参与者解析，不读取 {@code tf_nextNodeOperator}，避免把本次正在选择的
 * 下一办理人循环算进候选。</p>
 *
 * @author mldong
 */
public class SameAsAssigneeCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel model) {
        return Collections.emptyList();
    }

    @Override
    public List<Candidate> handle(TaskModel model, Execution execution) {
        if (model == null || execution == null) {
            return Collections.emptyList();
        }
        NodeModel previousNode = execution.getNodeModel();
        execution.setNodeModel(model);
        try {
            return CandidateSupport.toCandidates(TaskActorSupport.resolveDefaultActors(model, execution));
        } finally {
            execution.setNodeModel(previousNode);
        }
    }

    @Override
    public String getMessage() {
        return "与下一节点办理人一致候选人";
    }

    @Override
    public int getOrder() {
        return 150;
    }
}
