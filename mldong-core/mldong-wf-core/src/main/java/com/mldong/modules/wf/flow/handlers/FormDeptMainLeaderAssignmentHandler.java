package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.List;

/**
 * 获取表单指定 1–N 个部门的分管领导。
 *
 * @author mldong
 * @date 2026-11-26
 */
public class FormDeptMainLeaderAssignmentHandler implements AssignmentHandler {
    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        return FormDeptAssignSupport.resolve(model, execution, true);
    }

    @Override
    public String getMessage() {
        return "表单指定部门分管领导";
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
