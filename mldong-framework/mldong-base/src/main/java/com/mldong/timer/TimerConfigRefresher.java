package com.mldong.timer;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.properties.GlobalProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 本地调度与共享配置的有界收敛（基础调度契约 §3.3.4 / §4.2，2026-11-19）。
 *
 * <p>管理请求只会打到一个进程；其余进程的本地条目若不重读权威配置，就会永远按旧计划跑
 * （或被准入拒绝到重启为止）。这里按固定间隔把 Redis 里的启停状态与当前表达式对齐到本进程调度器：
 * 刷新窗口内不追补错过的触发点，也不继续放行旧计划。</p>
 *
 * <p>间隔由部署配置 {@code g.timer-config-refresh-seconds} 明确给出，验收实测值写进报告，
 * 不靠手工重启传播。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimerConfigRefresher {

    private final TimerCache timerCache;
    private final TimerScheduler timerScheduler;
    private final GlobalProperties globalProperties;

    private ScheduledExecutorService executor;

    @EventListener
    public void onStarted(ApplicationStartedEvent event) {
        if (globalProperties.isTimerTaskRunnerDisabledAll()) {
            return;
        }
        int seconds = Math.max(1, globalProperties.getTimerConfigRefreshSeconds());
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "timer-config-refresh");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(this::refreshQuietly, seconds, seconds, TimeUnit.SECONDS);
        log.info("定时任务配置收敛环已启动，间隔={}s（进程={}）", seconds,
                java.lang.management.ManagementFactory.getRuntimeMXBean().getName());
    }

    private void refreshQuietly() {
        try {
            refresh();
        } catch (Exception e) {
            // 收敛环自身异常不得拖垮应用；下一轮继续
            log.error("定时任务配置收敛异常，本轮跳过", e);
        }
    }

    /**
     * 逐条对齐：启停、当前表达式与本进程调度条目。
     *
     * @return 本轮实际发生变化的条目数（测试与验收可直接读返回值）
     */
    int refresh() {
        int changed = 0;
        Map<String, TimerTaskRunner> runners = SpringUtil.getBeansOfType(TimerTaskRunner.class);
        for (TimerTaskRunner runner : runners.values()) {
            if (runner.isXxlJob() || StrUtil.isEmpty(runner.getCron())) {
                continue;
            }
            String cacheKey = AopUtils.getTargetClass(runner).getSimpleName();
            if (globalProperties.getTimerTaskRunnerDisabledList().contains(cacheKey)) {
                timerScheduler.remove(cacheKey);
                continue;
            }
            TimerModel model;
            try {
                model = timerCache.get(cacheKey);
            } catch (Exception e) {
                log.warn("读取任务 {} 配置失败，本跳过一轮：{}", cacheKey, e.getMessage());
                continue;
            }
            if (model == null) {
                continue;   // 缺项由管理入口按注册信息核定恢复，收敛环不擅自写默认值覆盖
            }
            boolean running = ObjectUtil.equals(model.getState(), TimerStateEnum.RUNNING.getCode());
            String localPlan = timerScheduler.localPlan(cacheKey);
            if (!running) {
                if (localPlan != null) {
                    timerScheduler.remove(cacheKey);
                    changed++;
                    log.info("任务 {} 已停止：本进程撤下周期条目（原计划 {}）", cacheKey, localPlan);
                }
                continue;
            }
            if (!StrUtil.equals(localPlan, model.getRedisCron())) {
                try {
                    timerScheduler.schedule(cacheKey, model.getRedisCron(), runner);
                    changed++;
                    log.info("任务 {} 计划收敛：{} → {}（进程={}）", cacheKey,
                            localPlan == null ? "无条目" : localPlan, model.getRedisCron(),
                            java.lang.management.ManagementFactory.getRuntimeMXBean().getName());
                } catch (Exception e) {
                    log.error("任务 {} 按新计划装配失败，保留旧条目（下一轮重试）：{}", cacheKey, e.getMessage());
                }
            }
        }
        return changed;
    }
}
