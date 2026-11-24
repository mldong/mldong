package com.mldong.modules.wf.engine.handlers.impl;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.StartAndExecuteSupport;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessPublisher;
import com.mldong.modules.wf.engine.ex.JFlowException;
import com.mldong.modules.wf.engine.handlers.IHandler;
import com.mldong.modules.wf.engine.model.EndModel;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.SubProcessModel;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskTypeEnum;

import java.util.List;

/**
 *
 * 结束流程实例的处理器
 * @author mldong
 * @date 2023/5/29
 */
public class EndProcessHandler implements IHandler {
    private EndModel endModel;
    public EndProcessHandler(EndModel endModel) {
        this.endModel = endModel;
    }
    @Override
    public void handle(Execution execution) {
        List<ProcessTask> active = execution.getEngine().processTaskService()
                .getDoingTaskList(execution.getProcessInstanceId(), new String[]{});
        for (ProcessTask task : active) {
            if (!ProcessTaskTypeEnum.SECONDARY.getCode().equals(task.getTaskType())) {
                throw new JFlowException("存在未完成的主办任务,请确认.");
            }
        }
        for (ProcessTask task : active) {
            Dict args = Dict.create();
            if (execution.getArgs() != null) {
                args.putAll(execution.getArgs());
            }
            args.put(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
            execution.getEngine().executeProcessTask(task.getId(), FlowConst.AUTO_ID, args);
        }

        Integer submitType = execution.getArgs().get(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
        if (ObjectUtil.equals(submitType, ProcessSubmitTypeEnum.REJECT.getCode())) {
            execution.getEngine().processInstanceService().rejectProcessInstance(execution.getProcessInstanceId());
        } else {
            execution.getEngine().processInstanceService().finishProcessInstance(execution.getProcessInstanceId());
        }
        // 发布流程实例结束事件
        ProcessPublisher.notify(ProcessEvent.builder().eventType(ProcessEventTypeEnum.PROCESS_INSTANCE_END)
                .sourceId(execution.getProcessInstanceId()).build());
        ProcessInstance processInstance = execution.getProcessInstance();
        if (ObjectUtil.isNotNull(processInstance.getParentId())) {
            // 子流程结束后只执行一次父节点；新任务仍由父 execution 的正常建单链持久化。
            ProcessInstance parentInstance = execution.getEngine().processInstanceService()
                    .getById(processInstance.getParentId());
            if (parentInstance == null) {
                return;
            }
            ProcessModel pm = execution.getEngine().processDefineService()
                    .getProcessModel(parentInstance.getProcessDefineId());
            if (pm == null) {
                return;
            }
            NodeModel parentNode = pm.getNode(processInstance.getParentNodeName());
            if (!(parentNode instanceof SubProcessModel)) {
                return;
            }
            Execution newExecution = new Execution();
            newExecution.setEngine(execution.getEngine());
            newExecution.setProcessModel(pm);
            newExecution.setProcessInstance(parentInstance);
            newExecution.setProcessInstanceId(parentInstance.getId());
            newExecution.setArgs(execution.getArgs());
            newExecution.setOperator(StartAndExecuteSupport.realOperator(
                    execution.getOperator(), processInstance));
            ((SubProcessModel) parentNode).execute(newExecution);
            execution.addTasks(newExecution.getProcessTaskList());
        }
    }
}