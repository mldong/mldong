package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import org.dromara.hutool.extra.spring.SpringUtil;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 「表单指定岗位」处理器的字段解析与岗位成员合并档（issues/259）。
 *
 * <p>四档字段查找直接复用 {@link FormDeptAssignSupport#findFieldValue}，不改变旧支持类行为。
 * 岗位编码与最终 userId 均去重并保留首次出现顺序；单岗位查询异常只跳过该岗位。</p>
 *
 * @author mldong
 */
public final class FormPostAssignSupport {
    private FormPostAssignSupport() {
    }

    /**
     * 按表单中的 1–N 个岗位依次取成员，并按 userId 去重。
     *
     * @param model     当前任务节点
     * @param execution 当前执行上下文
     * @return 有序且去重的用户 ID 列表；失败时为空列表
     */
    public static List<String> resolve(TaskModel model, Execution execution) {
        List<String> result = new ArrayList<>();
        if (model == null || execution == null) {
            return result;
        }
        String taskName = model.getName();
        if (taskName == null || taskName.isEmpty()) {
            return result;
        }
        List<String> postCodes = postCodes(FormDeptAssignSupport.findFieldValue(execution.getArgs(), taskName));
        if (postCodes.isEmpty()) {
            return result;
        }
        PostApi postApi = findPostApi();
        if (postApi == null) {
            return result;
        }
        Set<String> seenUserIds = new LinkedHashSet<>();
        for (String postCode : postCodes) {
            List<String> userIds;
            try {
                userIds = postApi.findUserIdsByPostCode(postCode);
            } catch (RuntimeException ignored) {
                continue;
            }
            if (userIds == null) {
                continue;
            }
            for (String userId : userIds) {
                if (userId == null) {
                    continue;
                }
                String id = userId.trim();
                if (!id.isEmpty() && seenUserIds.add(id)) {
                    result.add(id);
                }
            }
        }
        return result;
    }

    private static List<String> postCodes(Object value) {
        List<String> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        List<Object> tokens = new ArrayList<>();
        if (value instanceof Collection) {
            tokens.addAll((Collection<?>) value);
        } else if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                tokens.add(Array.get(value, i));
            }
        } else {
            for (String token : Convert.toStr(value, "").split(",")) {
                tokens.add(token);
            }
        }
        Set<String> seen = new LinkedHashSet<>();
        for (Object token : tokens) {
            if (token == null) {
                continue;
            }
            String code = Convert.toStr(token, "").trim();
            if (!code.isEmpty() && seen.add(code)) {
                result.add(code);
            }
        }
        return result;
    }

    private static PostApi findPostApi() {
        try {
            return SpringUtil.getBean(PostApi.class);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
