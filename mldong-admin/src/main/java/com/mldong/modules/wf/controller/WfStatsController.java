package com.mldong.modules.wf.controller;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import com.mldong.base.CommonResult;
import com.mldong.modules.wf.service.ProcessInstanceStatsService;
import com.mldong.modules.wf.vo.StatsGroupRowVO;
import com.mldong.modules.wf.vo.StatsOverviewVO;
import com.mldong.modules.wf.vo.StatsTrendBucketVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * <p>
 * 工作流统计 前端控制器（stats 三 action：overview / trend / group，issues/103）
 * 全局分析口径，登录即可访问，**不配权限码**（不加 @SaCheckPermission）。
 * 契约见 jeeflow-doc spec 06 §4.2 / hub docs/wf-engine/12。
 * 注：boot3 按 AGENTS.md §4.6 拓扑从 boot2 逻辑**重写**而来（非 git merge）。
 * </p>
 *
 * @author mldong
 * @since 2026-09-03
 */
@RestController
@Tag(name = "工作流统计")
@RequiredArgsConstructor
public class WfStatsController {

    private final ProcessInstanceStatsService statsService;

    /**
     * 指标卡统计
     */
    @PostMapping("/wf/processInstance/stats/overview")
    @Operation(summary = "指标卡统计")
    public CommonResult<StatsOverviewVO> overview(@RequestBody Dict args) {
        String start = Convert.toStr(args.get("start"));
        String end = Convert.toStr(args.get("end"));
        Object stateInObj = args.get("stateIn");
        List<Integer> stateIn = stateInObj == null ? null : Convert.toList(Integer.class, stateInObj);
        return CommonResult.data(statsService.overview(start, end, stateIn));
    }

    /**
     * 时间趋势
     */
    @PostMapping("/wf/processInstance/stats/trend")
    @Operation(summary = "时间趋势")
    public CommonResult<List<StatsTrendBucketVO>> trend(@RequestBody Dict args) {
        String start = Convert.toStr(args.get("start"));
        String end = Convert.toStr(args.get("end"));
        String granularity = Convert.toStr(args.get("granularity"));
        return CommonResult.data(statsService.trend(start, end, granularity));
    }

    /**
     * 维度分组
     */
    @PostMapping("/wf/processInstance/stats/group")
    @Operation(summary = "维度分组")
    public CommonResult<List<StatsGroupRowVO>> group(@RequestBody Dict args) {
        String dimension = Convert.toStr(args.get("dimension"));
        String start = Convert.toStr(args.get("start"));
        String end = Convert.toStr(args.get("end"));
        Integer limit = Convert.toInt(args.get("limit"));
        return CommonResult.data(statsService.group(dimension, start, end, limit));
    }
}
