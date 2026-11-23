package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 获取表单指定用户所属部门分管领导
 *
 * <p>与 {@link FormUserDeptLeaderAssignmentHandler} 同一条取人链，末档换成部门的
 * {@code mainLeaderId}（单值）。失败语义同样返回空列表、不抛异常。</p>
 *
 * @author mldong
 * @date 2026-11-23
 */
public class FormUserDeptMainLeaderAssignmentHandler implements AssignmentHandler {
    private static DeptApi deptApi = SpringUtil.getBean(DeptApi.class);

    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> ids = new ArrayList<>();
        String userId = FormUserAssignSupport.firstUserId(
                FormUserAssignSupport.findFieldValue(execution.getArgs(), model.getName()));
        if (ObjectUtil.isEmpty(userId)) {
            return ids;
        }
        WfUserApi wfUserApi = ServiceContext.find(WfUserApi.class);
        Long deptId = Convert.toLong(wfUserApi.getDeptId(userId));
        if (deptId == null) {
            return ids;
        }
        Dict dict = deptApi.findById(deptId);
        if (ObjectUtil.isNotEmpty(dict)) {
            Long mainLeaderId = dict.getLong("mainLeaderId");
            if (mainLeaderId != null) {
                ids.add(mainLeaderId.toString());
            }
        }
        return ids;
    }

    @Override
    public String getMessage() {
        return "表单指定用户所属部门分管领导";
    }

    @Override
    public int getOrder() {
        return 80;
    }
}
