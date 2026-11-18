package com.mldong.timer;

import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.sys.entity.TaskExecutionQueue;
import com.mldong.modules.sys.enums.TaskExecutionQueueStateEnum;
import com.mldong.modules.sys.mapper.TaskExecutionHistoryMapper;
import com.mldong.modules.sys.mapper.TaskExecutionQueueMapper;
import com.mldong.modules.sys.provider.TaskExecutionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 队列正确性专项（基础方案 §7.4 / UC-0513 条款 1、2、5）。
 *
 * <p>钉的是三件事：</p>
 * <ol>
 *   <li>领取＝带旧状态条件的更新 ＋ 受影响行数检查；未领取不得调用 handler。</li>
 *   <li>状态回写与归档校验本次领取身份；身份已失不覆盖新领取者。</li>
 *   <li>悬挂判定按存活证据，不只看旧执行时间。</li>
 * </ol>
 */
class TaskExecutionClaimTest {

    static {
        // 纯单测没有 Spring/MyBatis 容器，条件更新用的 Lambda 列名需要 MP 的 TableInfo 缓存，
        // 否则 Wrappers.lambdaUpdate(...) 会在解析列名时抛"can not find lambda cache"。
        com.baomidou.mybatisplus.core.MybatisConfiguration configuration =
                new com.baomidou.mybatisplus.core.MybatisConfiguration();
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
                new org.apache.ibatis.builder.MapperBuilderAssistant(configuration, "");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                assistant, TaskExecutionQueue.class);
    }

    private TaskExecutionQueueMapper queueMapper;
    private TaskExecutionHistoryMapper historyMapper;
    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private TaskExecutionProvider provider;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        queueMapper = mock(TaskExecutionQueueMapper.class);
        historyMapper = mock(TaskExecutionHistoryMapper.class);
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        provider = new TaskExecutionProvider(queueMapper, historyMapper, redis);
    }

    private void claimGateAcquired(boolean acquired) {
        when(valueOps.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class)))
                .thenReturn(acquired);
    }

    @Test
    @DisplayName("领取成功：身份门 + 条件更新受影响 1 行")
    void claimSucceedsOnlyWithBothGates() {
        claimGateAcquired(true);
        when(queueMapper.update(any(TaskExecutionQueue.class), any())).thenReturn(1);

        assertTrue(provider.claimTask(10L, "owner-A"));
        verify(queueMapper).update(any(TaskExecutionQueue.class), any());
    }

    @Test
    @DisplayName("状态不符（0 行）＝未领取：回滚身份门，返回 false")
    void claimFailsWhenRowAlreadyTaken() {
        claimGateAcquired(true);
        when(queueMapper.update(any(TaskExecutionQueue.class), any())).thenReturn(0);

        assertFalse(provider.claimTask(11L, "owner-B"));
        // 条件更新 0 行 ⇒ 身份门必须按持有者回滚（CAS DEL），否则这行会被空占到租约过期
        verify(redis).execute(any(org.springframework.data.redis.core.script.RedisScript.class),
                anyList(), eq("owner-B"), eq("DEL"));
    }

    @Test
    @DisplayName("身份门未抢到：根本不做条件更新（未领取不得调用 handler 的前置）")
    void claimSkipsUpdateWhenGateBusy() {
        claimGateAcquired(false);

        assertFalse(provider.claimTask(12L, "owner-C"));
        verify(queueMapper, never()).update(any(TaskExecutionQueue.class), any());
    }

    @Test
    @DisplayName("领取条件只放行 0/9：验证 wrapper 里的旧状态条件（不是仅按 id 更新）")
    void claimCarriesOldStateCondition() {
        claimGateAcquired(true);
        when(queueMapper.update(any(TaskExecutionQueue.class), any())).thenAnswer(invocation -> {
            com.baomidou.mybatisplus.core.conditions.Wrapper<TaskExecutionQueue> wrapper =
                    invocation.getArgument(1);
            String sql = wrapper.getSqlSegment() + " " + wrapper.toString();
            assertTrue(sql.contains("task_state"), "领取必须带旧状态条件：" + sql);
            return 1;
        });

        assertTrue(provider.claimTask(13L, "owner-D"));
    }

    @Test
    @DisplayName("身份已失时状态回写被拒：不覆盖新领取者")
    void writeBackRejectedWithoutOwnership() {
        when(valueOps.get(anyString())).thenReturn("someone-else");

        assertFalse(provider.updateTaskStateByOwner(14L, "owner-E",
                TaskExecutionQueueStateEnum.FAILED_RETRY.getCode(), "x"));
        verify(queueMapper, never()).update(any(TaskExecutionQueue.class), any());
    }

    @Test
    @DisplayName("归档带领取身份：身份不符时不插历史、不删队列行")
    void archiveRefusesForeignOwner() {
        when(valueOps.get(anyString())).thenReturn("someone-else");

        assertFalse(provider.archiveTaskToHistory(15L, 2, new Date(), "owner-F"));
        verify(historyMapper, never()).insert(any(com.mldong.modules.sys.entity.TaskExecutionHistory.class));
        verify(queueMapper, never()).deleteById(any());
    }

    @Test
    @DisplayName("悬挂清理跳过仍持有租约的执行（存活证据，而非只看旧时间）")
    void hangingCleanerSkipsAliveClaims() {
        TaskExecutionQueue hanging = new TaskExecutionQueue();
        hanging.setId(16L);
        hanging.setTaskState(TaskExecutionQueueStateEnum.EXECUTING.getCode());
        hanging.setLatestExecutionTime(new Date(System.currentTimeMillis() - 3_600_000L));
        hanging.setErrorCount(0);
        hanging.setAllowMaxErrorCount(3);
        when(queueMapper.selectList(any())).thenReturn(Collections.singletonList(hanging));
        // 存活证据：领取键仍在位
        when(redis.hasKey(anyString())).thenReturn(true);

        int reset = provider.resetHangingTasks(10);

        assertEquals(0, reset, "存活的执行不得被抢回");
        verify(queueMapper, never()).updateById(any(TaskExecutionQueue.class));
    }

    @Test
    @DisplayName("无存活证据的悬挂行重置为待重试，且不增加错误计数")
    void hangingCleanerResetsDeadClaimWithoutCountingError() {
        TaskExecutionQueue hanging = new TaskExecutionQueue();
        hanging.setId(17L);
        hanging.setTaskState(TaskExecutionQueueStateEnum.EXECUTING.getCode());
        hanging.setLatestExecutionTime(new Date(System.currentTimeMillis() - 3_600_000L));
        hanging.setErrorCount(1);
        hanging.setAllowMaxErrorCount(3);
        when(queueMapper.selectList(any())).thenReturn(Collections.singletonList(hanging));
        when(redis.hasKey(anyString())).thenReturn(false);
        when(queueMapper.updateById(any(TaskExecutionQueue.class))).thenReturn(1);

        int reset = provider.resetHangingTasks(10);

        assertEquals(1, reset);
        assertEquals(Integer.valueOf(TaskExecutionQueueStateEnum.FAILED_RETRY.getCode()),
                hanging.getTaskState());
        assertEquals(Integer.valueOf(1), hanging.getErrorCount(), "重置不增加错误计数");
    }

    /** 消费侧：业务失败与归档失败必须分开（§5.2）。 */
    static class ProbeConsumer extends com.mldong.tasks.AbstractTaskExecutionTaskRunner {
        private final List<TaskExecutionQueueDTO> pending;
        private final Object bean;
        boolean leaseLost;

        ProbeConsumer(com.mldong.modules.sys.api.TaskExecutionApi api,
                      List<TaskExecutionQueueDTO> pending, Object bean) {
            super(api);
            this.pending = pending;
            this.bean = bean;
            this.taskExecutor = new DirectExecutorService();
        }

        @Override
        protected List<TaskExecutionQueueDTO> getPendingTasks() {
            return pending;
        }

        @Override
        protected Object resolveBean(String springBeanName) {
            return bean;
        }

        @Override
        protected boolean hasLostLease() {
            return leaseLost;
        }

        @Override
        public String getCron() {
            return "0/3 * * * * ?";
        }

        @Override
        public boolean isXxlJob() {
            return false;
        }

        @Override
        public String getName() {
            return "队列消费探针";
        }
    }

    private TaskExecutionQueueDTO row() {
        TaskExecutionQueueDTO dto = new TaskExecutionQueueDTO();
        dto.setId(100L);
        dto.setTaskName("队列消费探针");
        dto.setSpringBeanName("probeExecutor");
        dto.setBizId(1L);
        dto.setAllowMaxErrorCount(3);
        dto.setErrorCount(0);
        dto.setTaskState(TaskExecutionQueueStateEnum.NOT_STARTED.getCode());
        dto.setVariable("{}");
        return dto;
    }

    @Test
    @DisplayName("业务成功但归档抛错：不进错误计数、不重调业务")
    void archiveFailureDoesNotRetryBusiness() {
        com.mldong.modules.sys.api.TaskExecutionApi api =
                mock(com.mldong.modules.sys.api.TaskExecutionApi.class);
        java.util.concurrent.atomic.AtomicInteger businessCalls = new java.util.concurrent.atomic.AtomicInteger();
        TaskExecutor executor = (bizId, ext) -> {
            businessCalls.incrementAndGet();
            return true;
        };
        when(api.claimTask(anyLong(), anyString())).thenReturn(true);
        when(api.archiveTaskToHistory(anyLong(), anyInt(), any(Date.class), anyString()))
                .thenThrow(new RuntimeException("归档事务失败"));

        ProbeConsumer consumer = new ProbeConsumer(api, Collections.singletonList(row()), executor);
        consumer.action();

        assertEquals(1, businessCalls.get(), "业务只调用一次");
        verify(api, never()).incrementErrorCount(anyLong());
        verify(api).releaseClaim(eq(100L), anyString());
    }

    @Test
    @DisplayName("业务返回失败：按身份回写待重试（用队列枚举词汇）")
    void businessFailureCountsAndRetries() {
        com.mldong.modules.sys.api.TaskExecutionApi api =
                mock(com.mldong.modules.sys.api.TaskExecutionApi.class);
        TaskExecutor executor = (bizId, ext) -> false;
        when(api.claimTask(anyLong(), anyString())).thenReturn(true);
        when(api.incrementErrorCount(anyLong())).thenReturn(1);

        new ProbeConsumer(api, Collections.singletonList(row()), executor).action();

        verify(api).updateTaskStateByOwner(eq(100L), anyString(),
                eq(TaskExecutionQueueStateEnum.FAILED_RETRY.getCode()), anyString());
        verify(api, never()).updateTaskState(anyLong(), anyInt(), any());
    }

    @Test
    @DisplayName("未领取成功＝不调 handler")
    void unclaimedRowNeverCallsHandler() {
        com.mldong.modules.sys.api.TaskExecutionApi api =
                mock(com.mldong.modules.sys.api.TaskExecutionApi.class);
        java.util.concurrent.atomic.AtomicInteger businessCalls = new java.util.concurrent.atomic.AtomicInteger();
        TaskExecutor executor = (bizId, ext) -> {
            businessCalls.incrementAndGet();
            return true;
        };
        when(api.claimTask(anyLong(), anyString())).thenReturn(false);

        new ProbeConsumer(api, Collections.singletonList(row()), executor).action();

        assertEquals(0, businessCalls.get());
        verify(api, never()).archiveTaskToHistory(anyLong(), anyInt(), any(Date.class), anyString());
    }

    @Test
    @DisplayName("失租后停止领取后续工作")
    void leaseLostStopsClaiming() {
        com.mldong.modules.sys.api.TaskExecutionApi api =
                mock(com.mldong.modules.sys.api.TaskExecutionApi.class);
        ProbeConsumer consumer = new ProbeConsumer(api, Collections.singletonList(row()),
                (TaskExecutor) (bizId, ext) -> true);
        consumer.leaseLost = true;
        consumer.action();

        verify(api, never()).claimTask(anyLong(), anyString());
    }

    /** 同线程执行器：让消费链在测试里可确定性断言，不靠 sleep 碰运气。 */
    static class DirectExecutorService extends java.util.concurrent.AbstractExecutorService {
        @Override
        public void execute(Runnable command) {
            command.run();
        }

        @Override
        public void shutdown() {
        }

        @Override
        public List<Runnable> shutdownNow() {
            return Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {
            return false;
        }

        @Override
        public boolean isTerminated() {
            return false;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }
    }
}
