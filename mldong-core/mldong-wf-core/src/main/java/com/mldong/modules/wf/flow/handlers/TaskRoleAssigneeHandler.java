package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 根据任务节点唯一编码关联角色分配参与者
 */
public class TaskRoleAssigneeHandler implements AssignmentHandler {
    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> userIds = new ArrayList<>();
        String roleCode = model.getName();
        UserApi userApi = SpringUtil.getBean(UserApi.class);
        List<Dict> dictList = userApi.selectUserListByRoleCode(roleCode);
        if(ObjectUtil.isNotEmpty(dictList)) {
            for (Dict dict : dictList) {
                userIds.add(Convert.toStr(dict.get("id")));
            }
        }
        return new ArrayList<>();
    }

    @Override
    public String getMessage() {
        return "根据任务节点唯一编码关联角色分配参与者";
    }

    @Override
    public int getOrder() {
        return 60;
    }
}
