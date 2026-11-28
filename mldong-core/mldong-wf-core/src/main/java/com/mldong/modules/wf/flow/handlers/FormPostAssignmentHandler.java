package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.List;

/**
 * 表单指定岗位分配参与者。
 *
 * @author mldong
 */
public class FormPostAssignmentHandler implements AssignmentHandler {
    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        return FormPostAssignSupport.resolve(model, execution);
    }

    @Override
    public String getMessage() {
        return "表单指定岗位分配参与者";
    }

    @Override
    public int getOrder() {
        return 110;
    }
}
