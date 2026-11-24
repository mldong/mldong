package com.mldong.modules.wf.engine.handlers.impl;


import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.ex.JFlowException;
import com.mldong.modules.wf.engine.handlers.IHandler;
import com.mldong.modules.wf.engine.model.SubProcessModel;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.enums.FlowConst;

import java.util.Iterator;

/**
 * 启动子流程处理类
 * @author mldong
 * @date 2023/12/7
 */
public class StartSubProcessHandler implements IHandler {
    private SubProcessModel model;
    public StartSubProcessHandler(SubProcessModel model) {
        this.model = model;
    }
    @Override
    public void handle(Execution execution) {
        String processName = StrUtil.isBlank(model.getProcessName()) ? model.getName() : model.getProcessName();
        ProcessDefine processDefine = execution.getEngine().processDefineService()
                .getProcessDefineByVersion(processName, model.getVersion());
        if(processDefine == null) {
            throw new JFlowException("子流程" + processName + "定义不存在");
        }
        String operator = execution.getOperator();
        if(StrUtil.isBlank(operator)
                || FlowConst.AUTO_ID.equalsIgnoreCase(operator)
                || FlowConst.ADMIN_ID.equalsIgnoreCase(operator)) {
            operator = execution.getProcessInstance().getOperator();
        }
        // 复制父业务参数，剥除本次办理控制键与预指派人；不得污染父 execution，也不得让子流程继承父路由。
        Dict childArgs = Dict.create();
        if(execution.getArgs() != null) {
            childArgs.putAll(execution.getArgs());
        }
        childArgs.remove(FlowConst.SUBMIT_TYPE);
        childArgs.remove(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR);
        childArgs.remove(FlowConst.NEXT_NODE_OPERATOR);
        Iterator<String> keyIterator = childArgs.keySet().iterator();
        while(keyIterator.hasNext()) {
            if(keyIterator.next().startsWith(FlowConst.TASK_FORM_DATA_PREFIX)) {
                keyIterator.remove();
            }
        }
        Long parentId = execution.getProcessInstanceId();
        String parentNodeName = model.getName();
        ProcessInstance child = execution.getEngine().startProcessInstanceById(
                processDefine.getId(), operator, childArgs, parentId, parentNodeName);
        // 子 Start/建单/事件已由子 execution 自行落库；这里只复用顶层自办腿，不把子任务并回父 execution。
        execution.getEngine().autoExecuteInitialTasks(child, childArgs);
    }
}
