package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.util.Collections;
import java.util.List;

/**
 * 表单字段候选人。
 *
 * @author mldong
 */
public class FormFieldCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel model) {
        return Collections.emptyList();
    }

    @Override
    public List<Candidate> handle(TaskModel model, Execution execution) {
        if (model == null || execution == null) {
            return Collections.emptyList();
        }
        Object value = CandidateSupport.findFieldValue(execution.getArgs(), model.getName());
        return CandidateSupport.toCandidates(CandidateSupport.splitValues(value));
    }

    @Override
    public String getMessage() {
        return "表单字段候选人";
    }

    @Override
    public int getOrder() {
        return 160;
    }
}
