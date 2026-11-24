package com.mldong.modules.wf.engine.handlers.impl;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.engine.core.Execution;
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
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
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
        List<ProcessTask> doingTasks = execution.getEngine().processTaskService()
                .getDoingTaskList(execution.getProcessInstanceId(), new String[]{});
        // 先检查主办，再自动办结协办：主办未齐时整条结束路径零写入。
        for(ProcessTask task : doingTasks) {
            if(ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())
                    && ProcessTaskTypeEnum.MAJOR.getCode().equals(task.getTaskType())) {
                throw new JFlowException("存在未完成的主办任务,请确认.");
            }
        }
        for(ProcessTask task : doingTasks) {
            if(ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())
                    && ProcessTaskTypeEnum.SECONDARY.getCode().equals(task.getTaskType())) {
                execution.getEngine().processTaskService()
                        .finishProcessTask(task.getId(), FlowConst.AUTO_ID, execution.getArgs());
            }
        }
        Integer submitType = execution.getArgs().get(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
        if(ObjectUtil.equals(submitType, ProcessSubmitTypeEnum.REJECT.getCode())) {
            execution.getEngine().processInstanceService().rejectProcessInstance(execution.getProcessInstanceId());
        } else {
            execution.getEngine().processInstanceService().finishProcessInstance(execution.getProcessInstanceId());
        }
        // 发布流程实例结束事件
        ProcessPublisher.notify(ProcessEvent.builder().eventType(ProcessEventTypeEnum.PROCESS_INSTANCE_END).sourceId(execution.getProcessInstanceId()).build());
        ProcessInstance processInstance = execution.getProcessInstance();
        if(ObjectUtil.isNotNull(processInstance.getParentId())) {
            // 子实例结束时只恢复一次父流程；父模型/实例/操作人与本次参数共同构成回父上下文。
            ProcessInstance parentInstance = execution.getEngine().processInstanceService().getById(processInstance.getParentId());
            if(parentInstance == null) return;
            ProcessModel pm = execution.getEngine().processDefineService().getProcessModel(parentInstance.getProcessDefineId());
            if(pm == null) return;
            NodeModel parentNode = pm.getNode(processInstance.getParentNodeName());
            if(!(parentNode instanceof SubProcessModel)) return;
            SubProcessModel spm = (SubProcessModel) parentNode;
            Execution newExecution = new Execution();
            newExecution.setEngine(execution.getEngine());
            newExecution.setProcessModel(pm);
            newExecution.setProcessInstance(parentInstance);
            newExecution.setProcessInstanceId(parentInstance.getId());
            // 子任务 id 不能跨实例冒充父任务血缘，否则后续驳回会按父模型查不到子任务节点。
            newExecution.setOperator(
                    StrUtil.isBlank(execution.getOperator())
                            || FlowConst.AUTO_ID.equalsIgnoreCase(execution.getOperator())
                            || FlowConst.ADMIN_ID.equalsIgnoreCase(execution.getOperator())
                            ? processInstance.getOperator() : execution.getOperator());
            newExecution.setArgs(execution.getArgs());
            spm.execute(newExecution);
            execution.addTasks(newExecution.getProcessTaskList());
        }
    }
}