package com.mldong.timer;

import org.dromara.hutool.cron.CronUtil;
import org.dromara.hutool.cron.pattern.CronPattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 本地调度装配器（基础调度契约 2026-11-19）。
 *
 * <p>存在的意义：把"周期条目"与"真实处理器"的绑定收在一处。启动装配、start、运行态
 * update/reset 重排都走同一个 {@link #schedule}，因此重建条目不可能退化成空函数或只写时间戳的
 * 占位回调（Go 三栈的病灶形状）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimerScheduler {

    private final TimerExecutionGateway gateway;

    /** 本进程已装配条目 → 该条目建立时的计划表达式（收敛与准入都以此为比对基准）。 */
    private final java.util.Map<String, String> localPlans = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 校验表达式并返回参考解析结果；非法表达式抛异常（准备阶段用，先验后写）。
     */
    public void validate(String cron) {
        new CronPattern(cron);
    }

    /**
     * 建立/重建周期条目：任务体＝统一执行入口 → 真实 runner.action()。
     */
    public void schedule(String cacheKey, String cron, TimerTaskRunner runner) {
        validate(cron);
        CronUtil.remove(cacheKey);
        CronUtil.schedule(cacheKey, cron,
                () -> gateway.execute(cacheKey, runner, TimerExecutionGateway.Trigger.CRON, cron));
        localPlans.put(cacheKey, cron);
    }

    public void remove(String cacheKey) {
        CronUtil.remove(cacheKey);
        localPlans.remove(cacheKey);
    }

    public boolean isScheduled(String cacheKey) {
        return CronUtil.getScheduler().getTask(cacheKey) != null;
    }

    /** 本进程当前条目使用的表达式（无条目返回 null）。 */
    public String localPlan(String cacheKey) {
        return isScheduled(cacheKey) ? localPlans.get(cacheKey) : null;
    }
}
