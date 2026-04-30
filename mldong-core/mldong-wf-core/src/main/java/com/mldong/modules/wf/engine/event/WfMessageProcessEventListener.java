package com.mldong.modules.wf.engine.event;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.engine.util.WfMessageUtil;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import com.mldong.modules.wf.model.WfMessageModel;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.vo.ProcessInstanceVO;
import com.mldong.modules.wf.vo.ProcessTaskVO;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;


/**
 * wf内部流程事件监听器
 * 监听4大事件 → 组装消息全量字段 → 回调api接口
 */
@Component
public class WfMessageProcessEventListener implements ProcessEventListener {

    @Resource
    private ProcessTaskService processTaskService;
    @Resource
    private ProcessInstanceService processInstanceService;
    @Resource
    private UserApi userApi;
    /**
     * 工作流消息开关（application.yml 配置）
     */
    @Value("${g.wf-message-enabled:true}")
    private boolean wfMessageEnabled;
    @Override
    public void onEvent(ProcessEvent event) {
        // ========================
        // 开关关闭 → 直接跳过（性能0损耗）
        // ========================
        if (!wfMessageEnabled) {
            return;
        }
        ProcessEventTypeEnum eventType = event.getEventType();
        Long sourceId = event.getSourceId();
        if (ObjectUtil.isNull(sourceId)) {
            return;
        }
        // ========================
        // 全局异常捕获 → 绝不影响流程引擎
        // ========================
        try {
            switch (eventType) {
                case PROCESS_INSTANCE_START:
                    // 流程实例开始
                    handleInstanceStart(sourceId);
                    break;
                case PROCESS_INSTANCE_END:
                    // 流程实例结束
                    handleInstanceEnd(sourceId);
                    break;
                case PROCESS_TASK_START:
                    // 任务开始（生成待办）
                    handleTaskStart(sourceId);
                    break;
                case PROCESS_TASK_END:
                    // 任务结束（同意/拒绝/退回/重新提交）
                    handleTaskEnd(sourceId);
                    break;
                default:
                    break;
            }
        } catch (Throwable e) {
            // 只打日志，不抛出异常
            // 非常关键：引擎不会因为消息而中断
            e.printStackTrace();
        }
    }

    /**
     * 流程实例开始
     */
    private void handleInstanceStart(Long instanceId) {
        ProcessInstanceVO instance = processInstanceService.findById(instanceId);
        if (ObjectUtil.isNull(instance)) {
            return;
        }
        WfMessageModel model = new WfMessageModel();
        model.setEventType("INSTANCE_START");
        model.setProcessInstanceId(instanceId);
        model.setProcessName(instance.getDisplayName());
        model.setStartUserId(instance.getOperator());
        if(StrUtil.isNumeric(instance.getOperator())) {
            Dict user = userApi.findById(Long.valueOf(instance.getOperator()));
            model.setStartUserName(user.getStr("realName"));
            model.setStartUserObj(user);
        }
        // 流程开始无操作人、无节点、无接收人
        model.setUrl("/wf/process-instance/index?id=" + instanceId);
        WfMessageUtil.send(model);
    }

    /**
     * 流程实例结束（最终办结）
     */
    private void handleInstanceEnd(Long instanceId) {
        ProcessInstanceVO instance = processInstanceService.findById(instanceId);
        if (ObjectUtil.isNull(instance)) {
            return;
        }
        WfMessageModel model = new WfMessageModel();
        model.setEventType("INSTANCE_END");
        model.setProcessInstanceId(instanceId);
        model.setProcessName(instance.getDisplayName());
        model.setStartUserId(instance.getOperator());
        if(StrUtil.isNumeric(instance.getOperator())) {
            Dict user = userApi.findById(Long.valueOf(instance.getOperator()));
            model.setStartUserName(user.getStr("realName"));
            model.setStartUserObj(user);
        }
        // 流程办结接收人=发起人
        model.setReceiverUserIdList(CollectionUtil.newArrayList(instance.getCreateUser()));
        model.setUrl("/wf/process-instance/index?id=" + instanceId);
        WfMessageUtil.send(model);
    }

    /**
     * 任务开始（新待办、分支节点、退回重办 都会触发）
     */
    private void handleTaskStart(Long taskId) {
        ProcessTaskVO task = processTaskService.findById(taskId);
        if (ObjectUtil.isNull(task)) {
            return;
        }
        // ========================
        // ✅ 第一个节点（发起人自己填的表单）不发通知
        // ========================
        if (ObjectUtil.isNotNull(task.getExt()) && task.getExt().getBool(FlowConst.IS_FIRST_TASK_NODE)) {
            return;
        }
        ProcessInstanceVO instance = processInstanceService.findById(task.getProcessInstanceId());
        if (ObjectUtil.isNull(instance)) {
            return;
        }
        WfMessageModel model = new WfMessageModel();
        model.setEventType("TASK_START");
        model.setProcessInstanceId(instance.getId());
        model.setTaskId(taskId);
        model.setProcessName(instance.getDisplayName());
        model.setNodeName(task.getDisplayName());
        if(StrUtil.isNumeric(instance.getOperator())) {
            model.setStartUserId(instance.getOperator());
            Dict user = userApi.findById(Long.valueOf(instance.getOperator()));
            model.setStartUserName(user.getStr("realName"));
            model.setStartUserObj(user);
        }
        // 待办接收人=当前任务处理人
        model.setReceiverUserIdList(task.getTaskActorIdList());
        model.setUrl(StrUtil.format("/wf/process-task/todo?id={}&processInstanceId={}", taskId,task.getProcessInstanceId()));
        WfMessageUtil.send(model);
    }

    /**
     * 任务结束（每一步审批完成、拒绝、退回）
     */
    private void handleTaskEnd(Long taskId) {
        ProcessTaskVO task = processTaskService.findById(taskId);
        if (ObjectUtil.isNull(task)) {
            return;
        }
        ProcessInstanceVO instance = processInstanceService.findById(task.getProcessInstanceId());
        if (ObjectUtil.isNull(instance)) {
            return;
        }
        // ========================
        // ✅ 第一个节点（发起人自己填的表单）不发通知
        // ========================
        if (ObjectUtil.isNotNull(task.getExt()) && task.getExt().getBool(FlowConst.IS_FIRST_TASK_NODE)) {
            return;
        }
        WfMessageModel model = new WfMessageModel();
        model.setEventType("TASK_END");
        model.setProcessInstanceId(instance.getId());
        model.setTaskId(taskId);
        model.setProcessName(instance.getDisplayName());
        model.setNodeName(task.getDisplayName());
        model.setStartUserId(instance.getOperator());
        if(StrUtil.isNumeric(instance.getOperator())) {
            Dict user = userApi.findById(Long.valueOf(instance.getOperator()));
            model.setStartUserName(user.getStr("realName"));
            model.setStartUserObj(user);
        }
        model.setOperatorId(task.getOperator());
        if(StrUtil.isNumeric(task.getOperator())) {
            Dict operatorObj = userApi.findById(Long.valueOf(task.getOperator()));
            model.setOperatorName(operatorObj.getStr("realName"));
            model.setOperatorObj(operatorObj);
        }
        // 操作后的通知接收人=发起人
        model.setReceiverUserIdList(CollectionUtil.newArrayList(instance.getCreateUser()));
        // 关键：操作类型、审批意见
        model.setSubmitType(task.getExt().getInt(FlowConst.SUBMIT_TYPE));
        model.setRemark(task.getExt().getStr(FlowConst.APPROVAL_COMMENT));
        model.setUrl(StrUtil.format("/wf/process-task/done?id={}&processInstanceId={}", taskId,task.getProcessInstanceId()));
        WfMessageUtil.send(model);
    }
}