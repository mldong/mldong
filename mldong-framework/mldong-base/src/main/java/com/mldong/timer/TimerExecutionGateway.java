package com.mldong.timer;

import cn.hutool.core.util.StrUtil;
import com.mldong.properties.GlobalProperties;
import com.mldong.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 定时任务统一执行入口（基础调度契约 2026-11-19，方案 §4.1/§4.4/§4.5）。
 *
 * <p>周期触发与立即执行必须走同一个入口，否则"管理操作控制的是同一个执行器"无从谈起。
 * 入口负责四件事，缺一不可：</p>
 *
 * <ol>
 *   <li><b>准入重查</b>：执行前读权威配置（Redis 管理缓存）。已停止的任务、被管理操作换掉计划的
 *       旧候选在此被拒——"旧配置下尚未准入的候选作废"。</li>
 *   <li><b>进程内不重入</b>：同一任务在本进程内已有执行在途时直接跳过。</li>
 *   <li><b>集群协作</b>（仅 {@link TimerExecutionScope#CLUSTER}）：带持有者的租约互斥＋按触发标识去重；
 *       续租失败即标记失租，由扫描型任务停止领取后续工作。工作项级的重复处理防护在队列领取
 *       （条件更新＋受影响行数）那一层，本层不冒充"业务准确一次"。</li>
 *   <li><b>真实结果与留痕</b>：异常隔离在该任务（不拖垮调度线程），按既有日志习惯打一条
 *       含任务标识、触发来源、结果、耗时的日志。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimerExecutionGateway {

    private final TimerCache timerCache;
    private final GlobalProperties globalProperties;

    /** 进程内运行标记：同任务不重入。 */
    private final Set<String> inFlight = java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<String, Lease> activeLeases = new ConcurrentHashMap<>();
    private final ScheduledExecutorService renewer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "timer-lease-renew");
        thread.setDaemon(true);
        return thread;
    });

    /** 触发来源。 */
    public enum Trigger {
        /** 周期调度。 */
        CRON,
        /** 后台立即执行。 */
        IMMEDIATE
    }

    /** 当前执行上下文的触发来源与计划表达式（处理器内可读到，用于留痕/夹具取证）。 */
    private static final ThreadLocal<Trigger> CURRENT_TRIGGER = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_PLAN_CRON = new ThreadLocal<>();

    public static Trigger currentTrigger() {
        return CURRENT_TRIGGER.get() == null ? Trigger.IMMEDIATE : CURRENT_TRIGGER.get();
    }

    public static String currentPlanCron() {
        return CURRENT_PLAN_CRON.get();
    }

    /** 一次执行入口调用的结果（供立即执行接口回传真实结果，不返回假成功）。 */
    public static class Result {
        public final boolean executed;
        public final String reason;
        public final long costMs;
        public final Throwable error;

        Result(boolean executed, String reason, long costMs, Throwable error) {
            this.executed = executed;
            this.reason = reason;
            this.costMs = costMs;
            this.error = error;
        }

        public boolean isFailure() {
            return error != null;
        }
    }

    private static class Lease {
        final String key;
        final String owner;
        volatile boolean lost;

        Lease(String key, String owner) {
            this.key = key;
            this.owner = owner;
        }
    }

    /**
     * 统一执行入口。
     *
     * @param cacheKey  管理缓存/调度标识（类简单名）
     * @param runner    已注册的真实处理器（不接受用户提交的类名/脚本）
     * @param trigger   触发来源
     * @param planCron  调度条目建立时使用的表达式；null 表示立即执行
     */
    public Result execute(String cacheKey, TimerTaskRunner runner, Trigger trigger, String planCron) {
        long start = System.currentTimeMillis();
        TimerModel model = safeReadConfig(cacheKey);
        if (trigger == Trigger.CRON) {
            String reject = admitCron(model, planCron);
            if (reject != null) {
                return finish(cacheKey, trigger, false, reject, start, null);
            }
        }
        if (!inFlight.add(cacheKey)) {
            return finish(cacheKey, trigger, false, "本进程同任务仍在执行中（进程内不重入）", start, null);
        }
        String leaseKey = "TimerExec:" + cacheKey;
        String owner = StrUtil.uuid();
        boolean leaseHeld = false;
        ScheduledFuture<?> renewTask = null;
        try {
            CURRENT_TRIGGER.set(trigger);
            CURRENT_PLAN_CRON.set(planCron);
            if (runner.getExecutionScope() == TimerExecutionScope.CLUSTER) {
                int leaseSeconds = globalProperties.getTimerLeaseSeconds();
                leaseHeld = RedisUtil.lock(leaseKey, owner, leaseSeconds, TimeUnit.SECONDS);
                if (!leaseHeld) {
                    String holder = RedisUtil.getLockOwner(leaseKey);
                    return finish(cacheKey, trigger, false,
                            "集群租约被占用" + (holder == null ? "" : "，持有者=" + holder), start, null);
                }
                if (trigger == Trigger.CRON && !claimFirePoint(cacheKey, planCron, owner)) {
                    return finish(cacheKey, trigger, false, "该触发点已由同部署组其它进程领取", start, null);
                }
                Lease lease = new Lease(leaseKey, owner);
                activeLeases.put(cacheKey, lease);
                renewTask = scheduleRenew(leaseKey, lease, leaseSeconds);
            }
            runner.action();
            return finish(cacheKey, trigger, true, null, start, null);
        } catch (Throwable error) {
            log.error("定时任务执行异常，任务={} 触发={}", cacheKey, trigger, error);
            return finish(cacheKey, trigger, true, "执行异常", start, error);
        } finally {
            CURRENT_TRIGGER.remove();
            CURRENT_PLAN_CRON.remove();
            if (renewTask != null) {
                renewTask.cancel(false);
            }
            activeLeases.remove(cacheKey);
            if (leaseHeld) {
                // 只释放自己持有的租约：旧执行超时后不得删掉新执行的锁
                RedisUtil.releaseLock(leaseKey, owner);
            }
            inFlight.remove(cacheKey);
        }
    }

    /**
     * 立即执行入口：停止状态也允许显式跑一次，且不把周期状态改回运行。
     */
    public Result executeNow(String cacheKey, TimerTaskRunner runner) {
        return execute(cacheKey, runner, Trigger.IMMEDIATE, null);
    }

    /**
     * 失租标记：扫描型任务每领取一条前先查，失租后停止领取后续工作（§4.4.5）。
     */
    public boolean isLeaseLost(String cacheKey) {
        Lease lease = activeLeases.get(cacheKey);
        return lease != null && lease.lost;
    }

    private String admitCron(TimerModel model, String planCron) {
        if (model == null) {
            return "管理缓存缺项，暂停该任务准入（需 start 或 reset 重建）";
        }
        if (!TimerStateEnum.RUNNING.getCode().equals(model.getState())) {
            return "任务非运行状态，旧候选作废";
        }
        if (StrUtil.isNotEmpty(planCron) && !planCron.equals(model.getRedisCron())) {
            return "计划已切换（" + planCron + " → " + model.getRedisCron() + "），旧候选不再准入";
        }
        return null;
    }

    /**
     * 按触发标识去重：秒级粒度取秒桶，分钟及以上取分钟桶；保留期覆盖允许的候选延迟。
     * 同机多进程毫秒级同步，跨主机时钟偏移超出一个桶时会放行——工作项级仍由队列条件领取兜底，
     * 本层不声称"准确一次"。
     */
    private boolean claimFirePoint(String cacheKey, String planCron, String owner) {
        long epochSecond = System.currentTimeMillis() / 1000;
        long bucket = secondGranularity(planCron) ? 1 : 60;
        long stamp = epochSecond - (epochSecond % bucket);
        String fireKey = "TimerFire:" + cacheKey + ":" + stamp;
        return RedisUtil.lock(fireKey, owner, globalProperties.getTimerFireKeyTtlSeconds(), TimeUnit.SECONDS);
    }

    private boolean secondGranularity(String cron) {
        String second = StrUtil.splitTrim(cron, ' ').isEmpty() ? "*" : StrUtil.splitTrim(cron, ' ').get(0);
        return second.contains("/") || second.contains(",") || "*".equals(second) || "?".equals(second);
    }

    private ScheduledFuture<?> scheduleRenew(String leaseKey, Lease lease, int leaseSeconds) {
        long period = Math.max(1L, leaseSeconds / 3L);
        return renewer.scheduleAtFixedRate(() -> {
            if (!RedisUtil.renewLock(leaseKey, lease.owner, leaseSeconds, TimeUnit.SECONDS)) {
                lease.lost = true;
                log.warn("定时任务租约续期失败（已失租），任务键={}，扫描型任务将停止领取后续工作", leaseKey);
            }
        }, period, period, TimeUnit.SECONDS);
    }

    private TimerModel safeReadConfig(String cacheKey) {
        try {
            return timerCache.get(cacheKey);
        } catch (Exception e) {
            log.warn("读取任务配置失败，任务={}：{}", cacheKey, e.getMessage());
            return null;
        }
    }

    private Result finish(String cacheKey, Trigger trigger, boolean executed, String reason,
                          long start, Throwable error) {
        long cost = System.currentTimeMillis() - start;
        String outcome = error != null ? "失败" : (executed ? "成功" : "跳过");
        log.info("定时任务 {} 触发={} 结果={} 耗时={}ms {}", cacheKey, trigger, outcome, cost,
                reason == null ? "" : "原因=" + reason);
        return new Result(executed && error == null, error != null ? error.getMessage() : reason, cost, error);
    }
}
