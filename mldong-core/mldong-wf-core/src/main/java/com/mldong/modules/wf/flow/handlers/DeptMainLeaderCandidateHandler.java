package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.util.List;

/**
 * 指定部门分管领导候选人。
 *
 * @author mldong
 */
public class DeptMainLeaderCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel model) {
        return DeptLeaderCandidateHandler.resolve(model, true);
    }

    @Override
    public String getMessage() {
        return "指定部门分管领导候选人";
    }

    @Override
    public int getOrder() {
        return 140;
    }
}
