package com.mldong.modules.wf.model;

import cn.hutool.core.lang.Dict;
import lombok.Data;

import java.util.List;

/**
 * 工作流消息传输模型
 * wf层自动组装所有字段，sys层直接使用
 */
@Data
public class WfMessageModel {
    /**
     * 事件类型：
     * INSTANCE_START/INSTANCE_END
     * TASK_START/TASK_END
     */
    private String eventType;
    /** 流程实例ID */
    private Long processInstanceId;
    /** 任务ID */
    private Long taskId;
    /** 流程名称 */
    private String processName;
    /** 当前节点名称 */
    private String nodeName;

    // 人员信息
    /** 发起人ID */
    private String startUserId;
    /** 发起人名称 */
    private String startUserName;
    /** 启动人信息 */
    private Dict startUserObj;
    /** 当前操作人ID */
    private String operatorId;
    /** 当前操作人名称 */
    private String operatorName;
    /** 当前操作人信息 */
    private Dict operatorObj;
    /** 消息接收人ID */
    private List<String> receiverUserIdList;

    // 业务操作
    /** 提交类型 {@link com.mldong.modules.wf.enums.ProcessSubmitTypeEnum} */
    private Integer submitType;
    /** 审批/退回/驳回意见 */
    private String remark;

    // 前端跳转
    /** 流程/任务详情链接 */
    private String url;
}