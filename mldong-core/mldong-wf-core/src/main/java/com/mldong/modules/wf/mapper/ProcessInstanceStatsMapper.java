package com.mldong.modules.wf.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 流程实例统计 Mapper（stats 三 action 专用，只读聚合）
 * 全部纯列聚合，不读 variable JSON；口径以 jeeflow-doc spec 06 §4.2 为准。
 * </p>
 *
 * @author mldong
 * @since 2026-09-03
 */
@Mapper
public interface ProcessInstanceStatsMapper {

    /**
     * 实例按 state 计数（overview 状态卡）。
     * @param start 下界（create_time，可空）
     * @param end   上界（create_time，可空）
     * @param stateIn 统计的实例状态集合
     */
    List<Map<String, Object>> countInstanceByState(@Param("start") String start,
                                                   @Param("end") String end,
                                                   @Param("stateIn") List<Integer> stateIn);

    /** 今日新增实例数（create_time 在服务器当日，忽略 start/end/stateIn）。 */
    int countTodayNew();

    /**
     * 已完成（state=20）实例平均时长（秒）= MAX(task.finish_time) - instance.create_time。
     * 实例级指标，按 create_time 限定（start/end 可空）。
     */
    Integer avgCompletedInstanceDurationSeconds(@Param("start") String start, @Param("end") String end);

    /** 全系统进行中任务数（task_state=10）。 */
    int countPendingTask();

    /** 逾期未办任务数（task_state=10 且 expire_time 非空且 < now）。 */
    int countOverdueTask();

    /** 已完成任务计数（task_state=20）：{ total, countersign(perform_type=1), onTime(expire 非空且 finish<=expire), onTimeDenom(expire 非空) }。 */
    Map<String, Object> countCompletedTask();

    /** 发起量分桶（实例 create_time）：[{ bucket, started }]，bucket 由 SQL 侧按 granularity 格式化。 */
    List<Map<String, Object>> countInstanceStartedByBucket(@Param("start") String start,
                                                           @Param("end") String end,
                                                           @Param("granularity") String granularity);

    /** 办结量分桶（task_state=20 的 finish_time）：[{ bucket, finished }]。 */
    List<Map<String, Object>> countTaskFinishedByBucket(@Param("start") String start,
                                                        @Param("end") String end,
                                                        @Param("granularity") String granularity);

    /** 维度分组（9 dimension，除 stuckApprover 外的纯列分组）：[{ key, label, count, avgSeconds }]，按 count 降序，limit Top N。 */
    List<Map<String, Object>> groupByDimension(@Param("dimension") String dimension,
                                               @Param("start") String start,
                                               @Param("end") String end,
                                               @Param("limit") int limit);

    /** 积压人（stuckApprover）：进行中任务经 actor 表展开，每 actor 一行：[{ key, count }]，count=该人名下在办任务数，降序。 */
    List<Map<String, Object>> groupByStuckApprover(@Param("limit") int limit);
}
