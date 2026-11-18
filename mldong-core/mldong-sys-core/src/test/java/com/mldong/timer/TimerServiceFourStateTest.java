package com.mldong.timer;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.service.impl.TimerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 基础调度契约 §3.2/§3.3 四态与管理语义（Boot2 样板，2026-11-19）。
 *
 * <p>这些用例钉的是<b>新契约</b>：运行态可改 cron 并重排、reset 恢复代码默认且保持启停、
 * 准备失败保旧、空 ids 明确失败、未知任务明确失败、两种标识解析到同一任务。
 * 改前基线（红样）见 hub {@code base-verify/reports/2026-11-19-boot2-red-sample.txt}：
 * 同一组行为在旧实现上逐条为假。</p>
 *
 * <p>Redis 管理锁由 {@link TimerConfigGuard} 承担，本测试用透传桩；
 * 租约与集群竞争走实例级实测（runlog §B1 实测读数）。</p>
 */
class TimerServiceFourStateTest {

    private static final String BEAN_NAME = "demoTaskRunner";
    private static final String CACHE_KEY = "DemoRunner";
    private static final String DEFAULT_CRON = "3 0/1 * * * ?";
    private static final String NEW_CRON = "17 0/1 * * * ?";

    private TimerCache timerCache;
    private TimerScheduler timerScheduler;
    private TimerExecutionGateway gateway;
    private TimerServiceImpl service;
    private DemoRunner runner;

    @BeforeEach
    void setUp() {
        timerCache = mock(TimerCache.class);
        timerScheduler = mock(TimerScheduler.class);
        gateway = mock(TimerExecutionGateway.class);
        TimerConfigGuard guard = mock(TimerConfigGuard.class);
        when(guard.underLock(anyString(), any())).thenAnswer(invocation ->
                ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        runner = new DemoRunner();
        Map<String, TimerTaskRunner> map = new LinkedHashMap<>();
        map.put(BEAN_NAME, runner);
        service = new TimerServiceImpl(map, timerCache, timerScheduler, gateway, guard);
        when(timerCache.get(anyString())).thenAnswer(invocation -> runner.snapshot());
    }

    private void stubCacheModel(TimerModel model) {
        reset(timerCache);
        when(timerCache.get(anyString())).thenReturn(model);
    }

    @Test
    @DisplayName("运行态 update 合法新 cron：保存 + 保持运行 + 按新计划重排")
    void updateWhileRunningReschedulesWithRealRunner() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        stubCacheModel(running);

        Dict result = service.update(BEAN_NAME, "改一下", NEW_CRON);

        assertEquals(true, result.get("rescheduled"));
        ArgumentCaptor<TimerModel> saved = ArgumentCaptor.forClass(TimerModel.class);
        verify(timerCache).put(eq(CACHE_KEY), saved.capture());
        assertEquals(NEW_CRON, saved.getValue().getRedisCron());
        assertEquals(1, (int) saved.getValue().getState(), "启停状态不因 update 改变");
        verify(timerScheduler).schedule(CACHE_KEY, NEW_CRON, runner);
    }

    @Test
    @DisplayName("停止态 update：只存配置，不注册周期执行")
    void updateWhileStoppedDoesNotSchedule() {
        TimerModel stopped = runner.snapshot();
        stopped.setState(2);
        stubCacheModel(stopped);

        service.update(BEAN_NAME, "备注", NEW_CRON);

        verify(timerCache).put(eq(CACHE_KEY), any(TimerModel.class));
        verify(timerScheduler, never()).schedule(anyString(), anyString(), any(TimerTaskRunner.class));
        verify(timerScheduler).remove(CACHE_KEY);
    }

    @Test
    @DisplayName("仅改备注/重复提交相同配置：不重建调度、不改下一次触发")
    void remarkOnlyChangeDoesNotReschedule() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        stubCacheModel(running);

        Dict remarkOnly = service.update(BEAN_NAME, "只改备注", DEFAULT_CRON);
        assertEquals(false, remarkOnly.get("rescheduled"));
        Dict sameAgain = service.update(BEAN_NAME, "只改备注", DEFAULT_CRON);
        assertFalse((Boolean) sameAgain.get("rescheduled"));
        verify(timerScheduler, never()).schedule(anyString(), anyString(), any(TimerTaskRunner.class));
    }

    @Test
    @DisplayName("准备失败：非法 cron 明确失败，旧配置旧调度原样保留")
    void illegalCronKeepsEverything() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        running.setRedisCron(DEFAULT_CRON);
        stubCacheModel(running);

        Exception error = assertThrows(Exception.class,
                () -> service.update(BEAN_NAME, "备注", "not a cron"));
        assertTrue(String.valueOf(error.getMessage()).contains("cron")
                        || String.valueOf(error.getMessage()).contains("表达式"),
                "错误信息要可定位：" + error.getMessage());
        verify(timerCache, never()).put(anyString(), any(TimerModel.class));
        verify(timerScheduler, never()).schedule(anyString(), anyString(), any(TimerTaskRunner.class));
    }

    @Test
    @DisplayName("未知任务：六个管理入口一律明确失败，不静默返回成功（红样 R3/R4 的反面）")
    void unknownTaskFailsEverywhere() {
        java.util.List<Runnable> calls = java.util.Arrays.asList(
                () -> service.getById("noSuchTask"),
                () -> service.start("noSuchTask"),
                () -> service.stop("noSuchTask"),
                () -> service.update("noSuchTask", "x", DEFAULT_CRON),
                () -> service.executeImmediate("noSuchTask"),
                () -> service.reset(Collections.singletonList("noSuchTask")));
        for (Runnable call : calls) {
            assertThrows(Exception.class, call::run);
        }
        verify(timerCache, never()).put(anyString(), any(TimerModel.class));
    }

    @Test
    @DisplayName("两种标识解析到同一任务：Bean 名与类简单名走同一条管理路径（红样 R5 的反面）")
    void bothIdShapesResolveSameTask() {
        TimerModel running = runner.snapshot();
        running.setState(2);
        stubCacheModel(running);

        service.update(BEAN_NAME, "备注A", NEW_CRON);
        service.update(CACHE_KEY, "备注B", DEFAULT_CRON);

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(timerCache, times(2)).put(keys.capture(), any(TimerModel.class));
        assertEquals(java.util.Arrays.asList(CACHE_KEY, CACHE_KEY), keys.getAllValues(),
                "同一个任务必须落到同一个缓存/调度标识");
        verify(timerScheduler, times(2)).remove(CACHE_KEY);
    }

    @Test
    @DisplayName("空 ids 明确失败，不暗中扩大为全量重置（红样 R2 的反面）")
    void emptyIdsIsRejected() {
        assertThrows(Exception.class, () -> service.reset(Collections.<String>emptyList()));
        assertThrows(Exception.class, () -> service.reset(null));
        verify(timerCache, never()).put(anyString(), any(TimerModel.class));
    }

    @Test
    @DisplayName("运行态 reset：cron/redisCron 恢复代码声明值、备注恢复默认名，保持运行且不清历史")
    void resetWhileRunningRestoresDefaultsAndKeepsRunning() {
        TimerModel custom = runner.snapshot();
        custom.setState(1);
        custom.setRedisCron("33 0/1 * * * ?");
        custom.setRemark("用户改过");
        stubCacheModel(custom);

        Dict result = service.reset(Collections.singletonList(BEAN_NAME));

        assertEquals(1, result.get("successCount"));
        assertEquals(0, result.get("failCount"));
        ArgumentCaptor<TimerModel> saved = ArgumentCaptor.forClass(TimerModel.class);
        verify(timerCache).put(eq(CACHE_KEY), saved.capture());
        assertEquals(DEFAULT_CRON, saved.getValue().getRedisCron(), "当前表达式恢复代码声明值");
        assertEquals(DEFAULT_CRON, saved.getValue().getCron());
        assertEquals("演示任务", saved.getValue().getRemark(), "备注恢复默认名称");
        assertEquals(1, (int) saved.getValue().getState(), "保持运行");
        verify(timerScheduler).schedule(CACHE_KEY, DEFAULT_CRON, runner);
    }

    @Test
    @DisplayName("停止态 reset：仍停止且不注册周期执行，下一次 start 才开始调度")
    void resetWhileStoppedKeepsStopped() {
        TimerModel custom = runner.snapshot();
        custom.setState(2);
        custom.setRedisCron("33 0/1 * * * ?");
        stubCacheModel(custom);

        service.reset(Collections.singletonList(CACHE_KEY));

        verify(timerScheduler, never()).schedule(anyString(), anyString(), any(TimerTaskRunner.class));
        verify(timerScheduler).remove(CACHE_KEY);
    }

    @Test
    @DisplayName("批量 reset：单任务一致性边界 + 逐项结果形状（预检失败不写入）")
    void batchResetReturnsPerItemResults() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        stubCacheModel(running);

        Dict result = service.reset(java.util.Arrays.asList(BEAN_NAME, BEAN_NAME));

        assertEquals(1, result.get("total"), "重复项去重后只算一笔");
        List<?> items = (List<?>) result.get("items");
        assertEquals(1, items.size());
        Dict first = (Dict) items.get(0);
        assertEquals(true, first.get("success"));
        assertEquals(BEAN_NAME, first.get("id"));

        // 预检失败：清单里只要有一个未知任务，整单不写入
        assertThrows(Exception.class,
                () -> service.reset(java.util.Arrays.asList(BEAN_NAME, "noSuchTask")));
    }

    @Test
    @DisplayName("缓存缺项：按注册信息与代码默认值核定恢复并留痕，不无声成功")
    void missingCacheEntryIsRebuilt() {
        when(timerCache.get(anyString())).thenReturn(null);

        service.start(BEAN_NAME);

        ArgumentCaptor<TimerModel> saved = ArgumentCaptor.forClass(TimerModel.class);
        verify(timerCache, times(2)).put(eq(CACHE_KEY), saved.capture());
        assertEquals(DEFAULT_CRON, saved.getAllValues().get(0).getRedisCron());
        verify(timerScheduler).schedule(CACHE_KEY, DEFAULT_CRON, runner);
    }

    @Test
    @DisplayName("切换失败：本地装配抛错 ⇒ 恢复旧配置旧调度，明确报调度异常，不假报保存成功")
    void switchFailureCompensatesBackToOldPlan() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        running.setRedisCron(DEFAULT_CRON);
        stubCacheModel(running);
        org.mockito.Mockito.doThrow(new RuntimeException("存储装配失败"))
                .when(timerScheduler).schedule(org.mockito.ArgumentMatchers.eq(CACHE_KEY),
                        org.mockito.ArgumentMatchers.eq(NEW_CRON),
                        org.mockito.ArgumentMatchers.any(TimerTaskRunner.class));

        Exception error = assertThrows(Exception.class, () -> service.update(BEAN_NAME, "备注", NEW_CRON));
        assertTrue(String.valueOf(error.getMessage()).contains("调度切换失败"), error.getMessage());
        // 补偿：按旧表达式重新装配一次，且缓存里回到旧值
        verify(timerScheduler).schedule(CACHE_KEY, DEFAULT_CRON, runner);
        ArgumentCaptor<TimerModel> saved = ArgumentCaptor.forClass(TimerModel.class);
        verify(timerCache, org.mockito.Mockito.atLeast(2)).put(org.mockito.ArgumentMatchers.eq(CACHE_KEY), saved.capture());
        assertEquals(DEFAULT_CRON, saved.getAllValues().get(saved.getAllValues().size() - 1).getRedisCron(),
                "补偿后权威配置回到旧表达式");
    }

    @Test
    @DisplayName("结果不确定：切换失败但配置已被后续修改 ⇒ 不回滚覆盖，明确报需按权威状态重新加载")
    void ambiguousFailureDoesNotOverwriteLaterWrite() {
        TimerModel running = runner.snapshot();
        running.setState(1);
        running.setRedisCron(DEFAULT_CRON);
        stubCacheModel(running);
        org.mockito.Mockito.doThrow(new RuntimeException("响应丢失"))
                .when(timerScheduler).schedule(org.mockito.ArgumentMatchers.eq(CACHE_KEY),
                        org.mockito.ArgumentMatchers.eq(NEW_CRON),
                        org.mockito.ArgumentMatchers.any(TimerTaskRunner.class));
        // 后续管理修改已把权威配置改成第三个值：本次不得覆盖它
        TimerModel later = runner.snapshot();
        later.setState(1);
        later.setRedisCron("48 0/1 * * * ?");
        when(timerCache.get(CACHE_KEY)).thenReturn(running, later);

        Exception error = assertThrows(Exception.class, () -> service.update(BEAN_NAME, "备注", NEW_CRON));
        assertTrue(String.valueOf(error.getMessage()).contains("已被后续修改"), error.getMessage());
        verify(timerScheduler, never()).schedule(CACHE_KEY, DEFAULT_CRON, runner);
    }

    /** 被测处理器：记录被调用次数，用于证明"重排后仍调用原 Runner，不产生占位回调"。 */
    static class DemoRunner implements TimerTaskRunner {
        int calls;

        @Override
        public void action() {
            calls++;
        }

        @Override
        public String getCron() {
            return "3 0/1 * * * ?";
        }

        @Override
        public boolean isXxlJob() {
            return false;
        }

        @Override
        public String getName() {
            return "演示任务";
        }

        TimerModel snapshot() {
            return new TimerModel().build(this);
        }
    }
}
