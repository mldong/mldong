package com.mldong.modules.sys.service.impl;

import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.api.WfMessageHandler;
import com.mldong.modules.wf.model.WfMessageModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WfMessageHandlerImpl implements WfMessageHandler {

    // 仅用数字常量，不依赖wf枚举
    private static final int SUBMIT_AGREE = 1;
    private static final int SUBMIT_REJECT = 2;
    private static final int SUBMIT_ROLLBACK = 3;
    private static final int SUBMIT_ROLLBACK_TO_OPERATOR = 6;

    @Override
    public void sendMessage(WfMessageModel model) {
        String eventType = model.getEventType();
        Integer submitType = model.getSubmitType();
        switch (eventType) {
            case "TASK_START":
                handleTaskStart(model);
                break;
            case "TASK_END":
                handleTaskEnd(model, submitType);
                break;
            case "INSTANCE_END":
                handleInstanceEnd(model);
                break;
            default:
                log.info("[工作流消息] 未知事件类型:{}", eventType);
        }
    }

    /**
     * 待审批消息
     */
    private void handleTaskStart(WfMessageModel model) {
        String title = StrUtil.format("待审批：{}（{}）", model.getProcessName(), model.getNodeName());
        String content = StrUtil.format("{}发起的流程已到达【{}】节点，请及时处理。\n处理链接：{}",
                model.getStartUserName(), model.getNodeName(), model.getUrl());
        log.info("[工作流待办消息] 接收人:{}, 标题:{}, 内容:{}",
                model.getReceiverUserIdList(), title, content);
    }

    /**
     * 任务办结操作消息（同意/拒绝/退回）
     */
    private void handleTaskEnd(WfMessageModel model, Integer submitType) {
        String title;
        String content;
        if (submitType == null) {
            title = "流程通知";
            content = "流程状态已更新，请查看详情。";
        } else if (SUBMIT_AGREE == submitType) {
            title = StrUtil.format("节点审批通过：{}（{}）", model.getProcessName(), model.getNodeName());
            content = StrUtil.format("【{}】节点已由{}审批通过。审批意见：{}",
                    model.getNodeName(), model.getOperatorName(), model.getRemark());
        } else if (SUBMIT_REJECT == submitType) {
            title = StrUtil.format("流程已拒绝：{}（{}）", model.getProcessName(), model.getNodeName());
            content = StrUtil.format("你的流程在【{}】节点被{}拒绝。拒绝原因：{}",
                    model.getNodeName(), model.getOperatorName(), model.getRemark());
        } else if (SUBMIT_ROLLBACK == submitType) {
            title = StrUtil.format("流程已退回：{}（{}）", model.getProcessName(), model.getNodeName());
            content = StrUtil.format("{}将流程退回上一级，请重新处理。退回意见：{}",
                    model.getOperatorName(), model.getRemark());
        } else if (SUBMIT_ROLLBACK_TO_OPERATOR == submitType) {
            title = StrUtil.format("【退回修改】{}", model.getProcessName());
            content = StrUtil.format("{}将流程退回给你，请修改后重新提交。退回意见：{}",
                    model.getOperatorName(), model.getRemark());
        } else {
            title = "流程节点更新通知";
            content = "流程节点状态已变更，可前往查看。";
        }
        log.info("[工作流操作通知] 接收人:{}, 操作类型:{}, 标题:{}, 内容:{}",
                model.getReceiverUserIdList(), submitType, title, content);
    }

    /**
     * 流程整体办结
     */
    private void handleInstanceEnd(WfMessageModel model) {
        String title = StrUtil.format("流程已办结：{}", model.getProcessName());
        String content = "你发起的流程已全部审批完成，正式归档。";
        log.info("[工作流办结通知] 接收人:{}, 标题:{}, 内容:{}",
                model.getReceiverUserIdList(), title, content);
    }
}