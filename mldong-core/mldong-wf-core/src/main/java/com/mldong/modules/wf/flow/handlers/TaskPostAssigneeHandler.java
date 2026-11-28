package com.mldong.modules.wf.flow.handlers;

import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import org.dromara.hutool.extra.spring.SpringUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 根据任务节点唯一编码关联岗位分配参与者。
 *
 * <p>节点唯一编码即岗位编码；保留岗位 API 返回的用户顺序。节点或编码为空、岗位 API
 * 未注册、岗位无成员以及查询异常均返回空列表，不向引擎抛异常。</p>
 *
 * @author mldong
 */
public class TaskPostAssigneeHandler implements AssignmentHandler {
    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> userIds = new ArrayList<>();
        if (model == null) {
            return userIds;
        }
        String postCode = model.getName();
        if (postCode == null || postCode.isEmpty()) {
            return userIds;
        }
        PostApi postApi;
        try {
            postApi = SpringUtil.getBean(PostApi.class);
        } catch (RuntimeException ignored) {
            return userIds;
        }
        if (postApi == null) {
            return userIds;
        }
        try {
            List<String> members = postApi.findUserIdsByPostCode(postCode);
            if (members != null) {
                userIds.addAll(members);
            }
        } catch (RuntimeException ignored) {
            return new ArrayList<>();
        }
        return userIds;
    }

    @Override
    public String getMessage() {
        return "根据任务节点唯一编码关联岗位分配参与者";
    }

    @Override
    public int getOrder() {
        return 65;
    }
}
