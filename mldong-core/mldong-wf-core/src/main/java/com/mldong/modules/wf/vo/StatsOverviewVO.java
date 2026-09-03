package com.mldong.modules.wf.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 流程实例统计 · 指标卡（stats/overview 出参 data 本体）
 * 全局分析口径，不带 operator 过滤；一切数值只用纯列，不读 variable JSON。
 * 字段名与前端 apps/web-antd/src/api/wf/process-instance-stats.ts 逐字一致。
 *
 * @author mldong
 * @date 2026/9/3
 */
@ApiModel(value = "StatsOverviewVO", description = "流程实例指标卡统计")
@Data
public class StatsOverviewVO {
    @ApiModelProperty(value = "实例总数（按 stateIn 过滤后）")
    private int total;
    @ApiModelProperty(value = "进行中（state=10）")
    private int inProgress;
    @ApiModelProperty(value = "已完成（state=20）")
    private int completed;
    @ApiModelProperty(value = "已拒绝（state=45）")
    private int rejected;
    @ApiModelProperty(value = "已撤回（state=30）")
    private int withdrawn;
    @ApiModelProperty(value = "挂起（state=50）")
    private int suspended;
    @ApiModelProperty(value = "今日新增（create_time 在服务器当日，恒按当天，不受 start/end 影响）")
    private int todayNew;
    @ApiModelProperty(value = "已完成实例平均时长（秒）= MAX(task.finish_time) - instance.create_time")
    private int avgDurationSeconds;
    @ApiModelProperty(value = "驳回率 = rejected / max(1, completed + rejected)")
    private double rejectRate;
    @ApiModelProperty(value = "全系统进行中任务数（task_state=10，不受 stateIn 影响）")
    private int pendingTaskCount;
    @ApiModelProperty(value = "逾期未办任务数（task_state=10 且 expire_time 非空且 < now）")
    private int overdueTaskCount;
    @ApiModelProperty(value = "会签占比 = perform_type=1 已完成任务 / 全部已完成任务")
    private double countersignRate;
    @ApiModelProperty(value = "及时办结率 = finish_time<=expire_time 的已完成任务 / expire_time 非空已完成任务")
    private double onTimeRate;
}
