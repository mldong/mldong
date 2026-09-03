package com.mldong.modules.wf.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 流程实例统计 · 时间趋势单项（stats/trend 出参 data 数组项）
 * 连续桶补 0，按 start→end 枚举。
 * 字段名与前端 process-instance-stats.ts 的 StatsTrendBucket 逐字一致。
 *
 * @author mldong
 * @date 2026/9/3
 */
@ApiModel(value = "StatsTrendBucketVO", description = "时间趋势分桶项")
@Data
public class StatsTrendBucketVO {
    @ApiModelProperty(value = "桶键：hour=yyyy-MM-dd HH:00 / day=yyyy-MM-dd / week=yyyy-'W'ww / month=yyyy-MM")
    private String bucket;
    @ApiModelProperty(value = "发起量（实例 create_time 落桶）")
    private int started;
    @ApiModelProperty(value = "办结量（task_state=20 的 finish_time 落桶）")
    private int finished;
}
