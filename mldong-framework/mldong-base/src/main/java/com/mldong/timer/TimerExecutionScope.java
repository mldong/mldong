package com.mldong.timer;

/**
 * 定时任务执行范围（基础调度契约 2026-11-19）。
 *
 * <p>注册层显式声明，不按名字猜。术语来自十三栈基础调度方案 §4.4，各栈语义一致、实现可不同。</p>
 *
 * <ul>
 *   <li>{@link #PER_PROCESS}：每个有效进程都要执行（刷新本进程常量/本地缓存），进程内同任务不重入。
 *       框架既有行为＝逐进程，故 {@code TimerTaskRunner.getExecutionScope()} 的默认值也是它，
 *       避免"新增集群锁"把本地缓存刷新类任务压成单进程。</li>
 *   <li>{@link #CLUSTER}：扫描共享数据的任务（队列表、消息投递、日志落库等），同部署组内协作领取，
 *       不能每个 worker 重复处理同一份工作。</li>
 * </ul>
 */
public enum TimerExecutionScope {
    /** 逐进程：每个 worker 都执行本进程需要的那份。 */
    PER_PROCESS,
    /** 集群：同部署组内一份，触发点去重＋运行互斥。 */
    CLUSTER
}
