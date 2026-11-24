package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.FlowEngine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 顶层与子流程共用的 startAndExecute 自办语义。
 */
public final class StartAndExecuteSupport {
    private StartAndExecuteSupport() {}

    /**
     * 给启动快照中的初始 DOING 任务补真实发起人，并以 flow.auto + submitType=0 自办。
     * 任务已由各自实例的启动链持久化，这里不再并入或重复写入父 execution。
     */
    public static void applyInitialTasks(FlowEngine engine, Long instanceId,
                                         String applicant, Dict args) {
        List<ProcessTask> doing = engine.processTaskService()
                .getDoingTaskList(instanceId, new String[]{});
        for (ProcessTask task : doing) {
            engine.processTaskService().addTaskActor(task.getId(),
                    Collections.singletonList(applicant));
            Dict applyArgs = Dict.create();
            if (args != null) {
                applyArgs.putAll(args);
            }
            applyArgs.put(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.APPLY.getCode());
            Object next = applyArgs.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR);
            if (ObjectUtil.isNotEmpty(next)) {
                applyArgs.put(FlowConst.NEXT_NODE_OPERATOR, next);
            }
            engine.executeProcessTask(task.getId(), FlowConst.AUTO_ID, applyArgs);
        }
    }

    /**
     * 子实例只继承父业务参数；提交动作、任务表单控制键和预指派人不得跨实例污染。
     */
    public static Dict childArgs(Dict parentArgs) {
        Dict args = Dict.create();
        if (parentArgs != null) {
            args.putAll(parentArgs);
        }
        args.remove(FlowConst.SUBMIT_TYPE);
        args.remove(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR);
        for (String key : new ArrayList<>(args.keySet())) {
            if (key != null && key.startsWith(FlowConst.TASK_FORM_DATA_PREFIX)) {
                args.remove(key);
            }
        }
        return args;
    }

    /** 自动/管理员触发子流程时，子实例发起人回退为父实例的真实 operator。 */
    public static String realOperator(String operator, ProcessInstance parent) {
        if (parent == null) {
            return operator;
        }
        if (FlowConst.AUTO_ID.equalsIgnoreCase(operator)
                || FlowConst.ADMIN_ID.equalsIgnoreCase(operator)) {
            return parent.getOperator();
        }
        return operator;
    }
}
