package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.modules.sys.service.TimerService;
import com.mldong.timer.TimerModel;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 定时任务管理（基础调度契约 2026-11-19 换代）。
 *
 * <p>入口形状沿用前端现有调用（启停/立即执行传 id，reset 传 ids），
 * 变化在两处：未知任务与非法表达式一律明确失败；批量 reset 返回逐项结果。</p>
 */
@RestController
@Tag(name = "定时任务管理")
@RequiredArgsConstructor
public class TimerController {
    private final TimerService timerService;

    @PostMapping("/sys/timer/stop")
    @Operation(summary = "停止定时任务")
    @SaCheckPermission("sys:timer:stop")
    public CommonResult<Dict> stop(@RequestBody Dict param) {
        return CommonResult.data(timerService.stop(param.get("id", param.getStr("name"))));
    }
    @PostMapping("/sys/timer/start")
    @Operation(summary = "开始定时任务")
    @SaCheckPermission("sys:timer:stop")
    public CommonResult<Dict> start(@RequestBody Dict param) {
        return CommonResult.data(timerService.start(param.get("id", param.getStr("name"))));
    }
    @PostMapping("/sys/timer/update")
    @Operation(summary = "修改定时任务")
    @SaCheckPermission("sys:timer:update")
    public CommonResult<Dict> update(@RequestBody Dict param) {
        String id = param.get("id", param.getStr("name"));
        String remark = param.getStr("remark");
        String redisCron = param.getStr("redisCron");
        return CommonResult.data(timerService.update(id, remark, redisCron));
    }
    @PostMapping("/sys/timer/detail")
    @Operation(summary = "定时任务详情")
    @SaCheckPermission("sys:timer:detail")
    public CommonResult<TimerModel> detail(@RequestBody Dict param) {
        return CommonResult.data(timerService.getById(param.get("id", param.getStr("name"))));
    }
    @PostMapping("/sys/timer/page")
    @Operation(summary = "分页查询定时任务列表")
    @SaCheckPermission("sys:timer:page")
    public CommonResult<CommonPage<TimerModel>> page(@RequestBody Dict param) {
        return CommonResult.data(timerService.page(param));
    }
    @PostMapping("/sys/timer/reset")
    @Operation(summary = "重置定时任务（需显式 ids，返回逐项结果）")
    @SaCheckPermission("sys:timer:reset")
    public CommonResult<Dict> reset(@RequestBody Dict param) {
        Object ids = param.get("ids");
        List<String> targets = new ArrayList<>();
        if (ids instanceof Iterable) {
            for (Object item : (Iterable<?>) ids) {
                String value = Convert.toStr(item);
                if (value != null && !value.isEmpty()) {
                    targets.add(value);
                }
            }
        } else if (ids != null) {
            String[] parts = Convert.toStrArray(ids);
            if (parts != null) {
                CollectionUtil.addAll(targets, parts);
            }
        }
        return CommonResult.data(timerService.reset(targets));
    }
    @PostMapping("/sys/timer/executeImmediate")
    @Operation(summary = "立即执行（同步等待执行边界，失败不返回成功）")
    @SaCheckPermission("sys:timer:executeImmediate")
    public CommonResult<Dict> executeImmediate(@RequestBody Dict param) {
        return CommonResult.data(timerService.executeImmediate(param.get("id", param.getStr("name"))));
    }
}
