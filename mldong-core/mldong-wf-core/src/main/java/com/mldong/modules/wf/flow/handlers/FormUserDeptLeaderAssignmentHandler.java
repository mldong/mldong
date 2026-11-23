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
 * 获取表单指定用户所属部门经理
 *
 * <p>场景＝HR 代员工提交／代理申请：表单里给出被代理人的用户 id，取<b>该员工</b>部门的经理，
 * 与当前操作人无关。字段查找走 {@link FormUserAssignSupport#findFieldValue} 的四档并集，
 * 取人链＝用户 → 部门（{@code WfUserApi.getDeptId}）→ 经理（{@code DeptApi.findById} 的 leaderIds）。</p>
 *
 * <p>失败语义（字段缺失／值为空／用户不存在／无部门／部门不存在／无经理）一律返回空列表、不抛异常。</p>
 *
 * @author mldong
 * @date 2026-11-23
 */
public class FormUserDeptLeaderAssignmentHandler implements AssignmentHandler {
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
            ids.addAll(FormUserAssignSupport.splitLeaders(dict.getStr("leaderIds")));
        }
        return ids;
    }

    @Override
    public String getMessage() {
        return "表单指定用户所属部门经理";
    }

    @Override
    public int getOrder() {
        return 70;
    }
}
