package com.mldong.modules.wf.engine.handlers.impl;
import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.StartAndExecuteSupport;
import com.mldong.modules.wf.engine.ex.JFlowException;
import com.mldong.modules.wf.engine.handlers.IHandler;
import com.mldong.modules.wf.engine.model.SubProcessModel;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;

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
        ProcessDefine processDefine = execution.getEngine().processDefineService()
                .getProcessDefineByVersion(model.getProcessName(), model.getVersion());
        if (processDefine == null) {
            throw new JFlowException("子流程" + model.getProcessName() + "定义不存在");
        }
        Long parentId = execution.getProcessInstanceId();
        String parentNodeName = model.getName();
        String operator = StartAndExecuteSupport.realOperator(
                execution.getOperator(), execution.getProcessInstance());
        Dict childArgs = StartAndExecuteSupport.childArgs(execution.getArgs());
        ProcessInstance child = execution.getEngine().startProcessInstanceById(
                processDefine.getId(), operator, childArgs, parentId, parentNodeName);
        StartAndExecuteSupport.applyInitialTasks(
                execution.getEngine(), child.getId(), operator, childArgs);
    }
}
