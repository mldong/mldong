package com.mldong.modules.wf.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 流程实例统计 · 维度分组单项（stats/group 出参 data 数组项）
 * 按 count 降序（durationBucket 除外，固定 4 桶顺序）。
 * 字段名与前端 process-instance-stats.ts 的 StatsGroupRow 逐字一致；一切 id 为字符串。
 *
 * @author mldong
 * @date 2026/9/3
 */
@Schema(name = "StatsGroupRowVO", description = "维度分组行")
@Data
public class StatsGroupRowVO {
    @Schema(description = "分组键（id 一律字符串，防雪花 64 位精度丢失）")
    private String key;
    @Schema(description = "显示名（可空，前端走字典/用户表兜底）")
    private String label;
    @Schema(description = "计数")
    private int count;
    @Schema(description = "平均时长（秒）；仅 define/node 维度有")
    private Integer avgDurationSeconds;
}
