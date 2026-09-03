package com.mldong.modules.wf.service;

import com.mldong.modules.wf.vo.StatsGroupRowVO;
import com.mldong.modules.wf.vo.StatsOverviewVO;
import com.mldong.modules.wf.vo.StatsTrendBucketVO;

import java.util.List;

/**
 * <p>
 * 流程实例统计服务（stats 三 action：overview / trend / group）
 * 全局分析口径，不带 operator 过滤；全部纯列，不读 variable JSON。
 * 契约见 jeeflow-doc spec 06 §4.2 / hub docs/wf-engine/12。
 * </p>
 *
 * @author mldong
 * @since 2026-09-03
 */
public interface ProcessInstanceStatsService {

    /**
     * 指标卡统计。
     * @param start   yyyy-MM-dd HH:mm:ss（按实例 create_time，可空）
     * @param end     yyyy-MM-dd HH:mm:ss（可空）
     * @param stateIn 统计的实例状态集合（可空，缺省 [10,20,30,40,45,50]）
     */
    StatsOverviewVO overview(String start, String end, List<Integer> stateIn);

    /**
     * 时间趋势（连续桶补 0）。
     * @param granularity hour / day / week / month，非法抛业务异常
     * @throws com.mldong.exception.ServiceException 非法 granularity / 缺参
     */
    List<StatsTrendBucketVO> trend(String start, String end, String granularity);

    /**
     * 维度分组（9 dimension）。
     * @param limit 可空，默认 10，count 降序 Top N
     * @throws com.mldong.exception.ServiceException 不支持的 dimension
     */
    List<StatsGroupRowVO> group(String dimension, String start, String end, Integer limit);
}
