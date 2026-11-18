package com.mldong.timer;

import com.mldong.properties.GlobalProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 统一执行入口的准入与互斥判据（基础调度契约 §4.1/§4.2/§4.5）。
 *
 * <p>逐进程范围不取集群租约，因此本组用例不需要 Redis；集群租约与触发去重走实例级实测。</p>
 */
class TimerExecutionGatewayTest {

    private static final String KEY = "ProbeRunner";

    private TimerExecutionGateway gateway(TimerCache cache) {
        return new TimerExecutionGateway(cache, new GlobalProperties());
    }

    private TimerModel model(Integer state, String redisCron) {
        TimerModel model = new TimerModel();
        model.setTimerName(KEY);
        model.setState(state);
        model.setRedisCron(redisCron);
        model.setCron(redisCron);
        return model;
    }

    /** 只数调用次数的处理器：证明"重排后仍调用原 Runner"。 */
    static class CountingRunner implements TimerTaskRunner {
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
            return "计数夹具";
        }
    }

    @Test
    @DisplayName("周期触发：运行状态且计划版本一致才准入，真实 action 被调用")
    void cronAdmitsWhenPlanMatches() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(1, "3 0/1 * * * ?"));
        CountingRunner runner = new CountingRunner();

        TimerExecutionGateway.Result result =
                gateway(cache).execute(KEY, runner, TimerExecutionGateway.Trigger.CRON, "3 0/1 * * * ?");

        assertTrue(result.executed);
        assertNull(result.reason);
        assertEquals(1, runner.calls);
    }

    @Test
    @DisplayName("停止状态下的旧候选作废：不调 action")
    void staleCandidateRejectedWhenStopped() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(2, "3 0/1 * * * ?"));
        CountingRunner runner = new CountingRunner();

        TimerExecutionGateway.Result result =
                gateway(cache).execute(KEY, runner, TimerExecutionGateway.Trigger.CRON, "3 0/1 * * * ?");

        assertFalse(result.executed);
        assertTrue(String.valueOf(result.reason).contains("非运行状态"), result.reason);
        assertEquals(0, runner.calls, "未准入不得调用 action");
    }

    @Test
    @DisplayName("管理操作已切换计划：旧计划候选不再准入")
    void oldPlanCandidateRejectedAfterReschedule() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(1, "17 0/1 * * * ?"));
        CountingRunner runner = new CountingRunner();

        TimerExecutionGateway.Result result =
                gateway(cache).execute(KEY, runner, TimerExecutionGateway.Trigger.CRON, "3 0/1 * * * ?");

        assertFalse(result.executed);
        assertTrue(String.valueOf(result.reason).contains("计划已切换"), result.reason);
    }

    @Test
    @DisplayName("缓存缺项：暂停准入并给出可定位原因，不静默跑一遍")
    void missingConfigPausesAdmission() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(null);
        CountingRunner runner = new CountingRunner();

        TimerExecutionGateway.Result result =
                gateway(cache).execute(KEY, runner, TimerExecutionGateway.Trigger.CRON, "3 0/1 * * * ?");

        assertFalse(result.executed);
        assertTrue(String.valueOf(result.reason).contains("暂停该任务准入"), result.reason);
        assertEquals(0, runner.calls);
    }

    @Test
    @DisplayName("进程内同任务不重入：嵌套第二次调用被拒且原执行不受影响")
    void noReentryWithinProcess() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(1, "3 0/1 * * * ?"));
        final TimerExecutionGateway[] holder = new TimerExecutionGateway[1];
        final java.util.List<TimerExecutionGateway.Result> nested = new java.util.ArrayList<>();
        TimerTaskRunner reentrant = new TimerTaskRunner() {
            @Override
            public void action() {
                nested.add(holder[0].execute(KEY, this, TimerExecutionGateway.Trigger.IMMEDIATE, null));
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
                return "自入夹具";
            }
        };
        holder[0] = gateway(cache);

        TimerExecutionGateway.Result outer =
                holder[0].execute(KEY, reentrant, TimerExecutionGateway.Trigger.CRON, "3 0/1 * * * ?");

        assertTrue(outer.executed);
        assertEquals(1, nested.size());
        assertFalse(nested.get(0).executed, "同任务在途时不得重入");
        assertTrue(String.valueOf(nested.get(0).reason).contains("不重入"), nested.get(0).reason);
        verify(cache, times(2)).get(KEY);
    }

    @Test
    @DisplayName("执行异常隔离在任务内：入口返回失败结果，不把异常抛给调度线程")
    void actionFailureIsIsolated() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(1, "3 0/1 * * * ?"));
        TimerTaskRunner broken = new TimerTaskRunner() {
            @Override
            public void action() {
                throw new IllegalStateException("处理器炸了");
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
                return "坏夹具";
            }
        };

        TimerExecutionGateway.Result result =
                gateway(cache).execute(KEY, broken, TimerExecutionGateway.Trigger.IMMEDIATE, null);

        assertTrue(result.isFailure());
        assertNotNull(result.error);
        assertTrue(result.costMs >= 0);
    }

    @Test
    @DisplayName("立即执行不要求运行状态：停止状态也能显式跑一次，且不改启停")
    void immediateAllowedWhileStopped() {
        TimerCache cache = mock(TimerCache.class);
        when(cache.get(anyString())).thenReturn(model(2, "3 0/1 * * * ?"));
        CountingRunner runner = new CountingRunner();

        TimerExecutionGateway.Result result =
                gateway(cache).executeNow(KEY, runner);

        assertTrue(result.executed);
        assertEquals(1, runner.calls);
        assertEquals(2, cache.get(KEY).getState(), "立即执行不把周期状态改回运行");
    }
}
