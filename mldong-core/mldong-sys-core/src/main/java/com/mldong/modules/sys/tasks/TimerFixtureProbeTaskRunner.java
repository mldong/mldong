package com.mldong.modules.sys.tasks;

import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.timer.TimerExecutionGateway;
import com.mldong.timer.TimerExecutionScope;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 定时任务真执行夹具（2026-11-19 基础调度契约 §7.1，专项验收唯一取证照）。
 *
 * <p>它把"action 真的跑过"变成可从<b>隔离存储读回</b>的独立副作用，避免拿管理链写出的
 * 时间戳自证执行。仅在显式测试装配下注册：{@code g.timer-fixture-enabled=true}；
 * 正式部署默认关闭，不给系统增加任意执行接口。</p>
 *
 * <p>行为配置经既有配置面 {@code remark} 下发，形状＝
 * {@code <轮次令牌>;mode=<success|fail|block>;hold=<秒>}（探针自己写入，不是新的执行入口）：</p>
 * <ul>
 *   <li>{@code success}：写一条成功记录。</li>
 *   <li>{@code fail}：写一条失败记录后抛业务异常（验"执行失败不出现成功历史"）。</li>
 *   <li>{@code block}：阻塞到 {@code mldong_timer_release:<轮次>} 出现或 {@code hold} 秒超时，
 *       用于在途重排／进程内竞争／停机等待场景。</li>
 * </ul>
 */
@Slf4j
@Component("timerFixtureProbe")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "g", name = "timer-fixture-enabled", havingValue = "true")
public class TimerFixtureProbeTaskRunner implements TimerTaskRunner {

    /** 与工装（scripts/contract-tests/timer_probe.py）同一串，改动必须两处同步。 */
    public static final String STORE_PREFIX = "mldong_timer_fixture:";
    public static final String RELEASE_PREFIX = "mldong_timer_release:";
    public static final String TASK_NAME = "定时任务真执行夹具";
    public static final String DEFAULT_CRON = "3 0/1 * * * ?";
    private static final int STORE_TTL_SECONDS = 900;

    private final StringRedisTemplate stringRedisTemplate;
    private final AtomicInteger seq = new AtomicInteger();

    private static final String PROCESS_ID = ManagementFactory.getRuntimeMXBean().getName()
            + "-" + Integer.toHexString((int) (System.nanoTime() % 0xFFFF));

    @Override
    public void action() {
        // 身份在准入时刻定稿：读当前生效配置，阻塞期间被改 remark 也不丢本轮身份
        FixtureConfig config = FixtureConfig.parse(currentRemark());
        TimerExecutionGateway.Trigger trigger = TimerExecutionGateway.currentTrigger();
        String planCron = StrUtil.blankToDefault(TimerExecutionGateway.currentPlanCron(), DEFAULT_CRON);
        long waitedUntil = System.currentTimeMillis()
                + (config.blocked ? TimeUnit.SECONDS.toMillis(config.holdSeconds) : 0);
        if (config.blocked) {
            while (System.currentTimeMillis() < waitedUntil
                    && stringRedisTemplate.opsForValue().get(RELEASE_PREFIX + config.round) == null) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            stringRedisTemplate.delete(RELEASE_PREFIX + config.round);
        }
        String result = config.failed ? "fail" : "success";
        emit(config, trigger, planCron, result);
        if (config.failed) {
            throw new IllegalStateException("夹具按配置主动失败：round=" + config.round);
        }
    }

    private String currentRemark() {
        try {
            com.mldong.timer.TimerCache cache = SpringUtil.getBean(com.mldong.timer.TimerCache.class);
            com.mldong.timer.TimerModel model = cache.get(getTimerKey());
            return model == null ? null : model.getRemark();
        } catch (Exception e) {
            log.warn("夹具读取自身配置失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 副作用落点：Redis 固定全局前缀（不带各栈 cache 前缀），value 由执行时刻写出。
     * 验收方另从存储读回，不经过管理链。
     */
    private void emit(FixtureConfig config, TimerExecutionGateway.Trigger trigger,
                      String planCron, String result) {
        if (StrUtil.isEmpty(config.round)) {
            log.warn("夹具未带轮次令牌，本次不写记录（残留不作证据）");
            return;
        }
        int index = seq.incrementAndGet();
        long counter = stringRedisTemplate.opsForValue()
                .increment("mldong_timer_fixture_seq:" + config.round, 1L);
        String body = String.format(
                "{\"round\":\"%s\",\"task\":\"%s\",\"process\":\"%s\",\"trigger\":\"%s\","
                        + "\"planCron\":\"%s\",\"executedAt\":\"%s\",\"result\":\"%s\",\"seq\":%d}",
                config.round, getTimerKey(), PROCESS_ID,
                trigger == TimerExecutionGateway.Trigger.CRON ? "cron" : "manual",
                planCron, LocalDateTime.now(), result, Math.max(index, counter));
        stringRedisTemplate.opsForValue().set(STORE_PREFIX + config.round + ":" + counter, body,
                STORE_TTL_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public String getCron() {
        return DEFAULT_CRON;
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return TASK_NAME;
    }

    /**
     * 夹具声明集群范围：专项要能验"同一触发点同部署组最多一份"。
     */
    @Override
    public TimerExecutionScope getExecutionScope() {
        return TimerExecutionScope.CLUSTER;
    }

    /** 管理缓存/调度标识＝类简单名，与 TimerService 的统一解析一致。 */
    public String getTimerKey() {
        return "TimerFixtureProbeTaskRunner";
    }

    /** remark 形状解析：{@code <round>;mode=<success|fail|block>;hold=<秒>}。 */
    static class FixtureConfig {
        String round = "";
        boolean blocked;
        boolean failed;
        int holdSeconds = 10;

        static FixtureConfig parse(String remark) {
            FixtureConfig config = new FixtureConfig();
            if (StrUtil.isEmpty(remark)) {
                return config;
            }
            for (String part : remark.split(";")) {
                if (!part.contains("=")) {
                    config.round = part;
                    continue;
                }
                String key = part.substring(0, part.indexOf('='));
                String value = part.substring(part.indexOf('=') + 1);
                if ("mode".equals(key)) {
                    config.blocked = "block".equals(value);
                    config.failed = "fail".equals(value);
                } else if ("hold".equals(key)) {
                    config.holdSeconds = Integer.parseInt(value.replaceAll("\\D", "").isEmpty()
                            ? "10" : value.replaceAll("\\D", ""));
                }
            }
            return config;
        }
    }
}
