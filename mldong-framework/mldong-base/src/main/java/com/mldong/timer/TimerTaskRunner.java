package com.mldong.timer;

/**
 *
 * 定时器执行者
 * <p>
 * 定时器都要实现本接口，并需要把实现类加入到spring容器中 *
 * @author mldong
 * @date 2023-09-21
 */
public interface TimerTaskRunner {

    /**
     * 任务执行的具体内容
     */
    void action();
    String getCron();
    boolean isXxlJob();
    String getName();

    /**
     * 执行范围（基础调度契约 2026-11-19，方案 §4.4）。
     * <p>默认 {@link TimerExecutionScope#PER_PROCESS}＝保持框架既有行为（每个进程各跑各的），
     * 扫描共享数据的任务必须显式改为 {@link TimerExecutionScope#CLUSTER}，
     * 不能反过来给所有任务统一套一把集群锁。</p>
     */
    default TimerExecutionScope getExecutionScope() {
        return TimerExecutionScope.PER_PROCESS;
    }
}
