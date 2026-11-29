package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.enums.FlowConst;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 任务参与者解析的共用纯函数（issues/260）。
 *
 * <p>建单与 {@code SameAsAssigneeCandidateHandler} 共用默认参与者解析；请求级
 * {@code tf_nextNodeOperator} 只在建单入口覆盖默认结果，候选页不得读取它。</p>
 *
 * @author mldong
 */
public final class TaskActorSupport {
    private TaskActorSupport() {
    }

    /**
     * 建单参与者解析：本次指定的下一节点办理人优先，否则走节点默认参与者。
     */
    public static List<String> resolveActors(TaskModel model, Execution execution) {
        if (model == null || execution == null || execution.getArgs() == null) {
            return new ArrayList<>();
        }
        Object nextNodeOperator = execution.getArgs().get(FlowConst.NEXT_NODE_OPERATOR);
        if (nextNodeOperator != null && !nextNodeOperator.toString().trim().isEmpty()) {
            List<String> result = new ArrayList<>();
            if (nextNodeOperator instanceof String) {
                for (String item : ((String) nextNodeOperator).split(",")) {
                    add(result, item);
                }
            } else {
                addValue(result, nextNodeOperator);
            }
            return result;
        }
        return resolveDefaultActors(model, execution);
    }

    /**
     * 默认参与者解析：固定／变量 assignee 优先，为空时才走 assignmentHandler。
     * 不读取 {@code tf_nextNodeOperator}。
     */
    public static List<String> resolveDefaultActors(TaskModel model, Execution execution) {
        List<String> result = new ArrayList<>();
        if (model == null || execution == null) {
            return result;
        }
        Dict args = execution.getArgs() == null ? Dict.create() : execution.getArgs();
        String assignee = model.getAssignee();
        if (StrUtil.isNotBlank(assignee)) {
            for (String raw : assignee.split(",")) {
                String token = raw.trim();
                if (token.isEmpty()) {
                    continue;
                }
                if (token.contains("applicant")) {
                    ProcessInstance instance = execution.getProcessInstance();
                    if (instance == null || StrUtil.isBlank(instance.getOperator())) {
                        continue;
                    }
                    token = token.replace("applicant", instance.getOperator());
                }
                Object value = args.get(token);
                if (value == null) {
                    add(result, token);
                } else {
                    addValue(result, value);
                }
            }
        }
        if (result.isEmpty() && StrUtil.isNotBlank(model.getAssignmentHandler())) {
            try {
                AssignmentHandler handler = ReflectUtil.newInstance(model.getAssignmentHandler());
                if (handler != null) {
                    addAll(result, handler.assign(model, execution));
                }
            } catch (RuntimeException ignored) {
                // 处理类缺失或查询失败时返回空候选，不向流程抛异常。
            }
        }
        return result;
    }

    private static void addValue(List<String> result, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) {
                add(result, item);
            }
        } else if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                add(result, Array.get(value, i));
            }
        } else {
            add(result, value);
        }
    }

    private static void addAll(List<String> result, List<String> values) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            add(result, value);
        }
    }

    private static void add(List<String> result, Object value) {
        if (value == null) {
            return;
        }
        String id = value.toString().trim();
        if (!id.isEmpty() && !result.contains(id)) {
            result.add(id);
        }
    }
}
