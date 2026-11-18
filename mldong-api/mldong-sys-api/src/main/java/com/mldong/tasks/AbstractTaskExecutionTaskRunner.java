package com.mldong.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.thread.ThreadUtil;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.util.JsonTool;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.sys.enums.TaskExecutionHistoryStateEnum;
import com.mldong.modules.sys.enums.TaskExecutionQueueStateEnum;
import com.mldong.timer.TaskExecutor;
import com.mldong.timer.TimerExecutionGateway;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

/**
 * 任务调度器抽象基类（基础调度契约 2026-11-19 换代，方案 §5.2）。
 *
 * <p>三条硬线：</p>
 * <ol>
 *   <li><b>领取条件化</b>：只有 {@link TaskExecutionApi#claimTask} 返回 true 才调用 handler；
 *       未领取（他人已领、状态不符、身份未建立）直接返回，绝不"更新一下状态就当成我的活"。</li>
 *   <li><b>业务失败与归档失败分离</b>：业务成功之后归档（插历史＋删队列）抛错，
 *       只记基础设施错误日志，不进错误计数、不触发重试、不重调业务。</li>
 *   <li><b>身份回写</b>：状态回写与归档都校验本次领取身份；失租后停止领取后续工作。</li>
 * </ol>
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractTaskExecutionTaskRunner implements TimerTaskRunner {

    protected final TaskExecutionApi taskExecutionApi;

    /** 任务扫描器扫的是共享队列表 ⇒ 集群范围协作领取，不能每个 worker 重复处理同一份工作。 */
    @Override
    public com.mldong.timer.TimerExecutionScope getExecutionScope() {
        return com.mldong.timer.TimerExecutionScope.CLUSTER;
    }

    // 创建自定义线程池用于异步执行任务（测试可替换为同线程执行器，便于确定性断言）
    protected ExecutorService taskExecutor = ThreadUtil.newExecutor();

    @Override
    public void action() {
        try {
            List<TaskExecutionQueueDTO> pendingTasks = getPendingTasks();
            for (TaskExecutionQueueDTO task : pendingTasks) {
                if (hasLostLease()) {
                    log.warn("已失租，停止领取后续工作：本批剩余 {} 条留待下一次触发或他人领取",
                            pendingTasks.size());
                    return;
                }
                executeTask(task);
            }
        } catch (Exception e) {
            log.error("任务调度执行异常", e);
        }
    }

    /**
     * 获取待执行的任务列表，由子类实现具体逻辑
     * @return 任务列表
     */
    protected abstract List<TaskExecutionQueueDTO> getPendingTasks();

    /**
     * 执行单个任务（异步方式）。领取失败＝本次不是我的活，直接返回且不调用 handler。
     * @param task 任务队列记录
     */
    protected void executeTask(TaskExecutionQueueDTO task) {
        String claimOwner = UUID.randomUUID().toString();
        boolean claimed;
        try {
            claimed = taskExecutionApi.claimTask(task.getId(), claimOwner);
        } catch (Exception e) {
            log.error("领取任务失败，任务ID: {}", task.getId(), e);
            return;
        }
        if (!claimed) {
            log.debug("任务未被本次领取（已被其它消费者接管），跳过 handler，任务ID: {}", task.getId());
            return;
        }
        try {
            taskExecutor.submit(() -> doExecuteTask(task, claimOwner));
        } catch (Exception e) {
            log.error("提交任务到线程池失败，任务ID: {}", task.getId(), e);
            // 业务还没开始：按基础设施失败处理，回滚领取状态让下一轮重领，不计业务错误
            handleNotStarted(task, claimOwner, "任务未能进入执行：" + e.getMessage());
        }
    }

    /**
     * 实际执行任务逻辑
     * @param task 任务队列记录
     * @param claimOwner 本次领取身份
     */
    private void doExecuteTask(TaskExecutionQueueDTO task, String claimOwner) {
        boolean success;
        String failureReason;
        try {
            Object bean = resolveBean(task.getSpringBeanName());
            if (!(bean instanceof TaskExecutor)) {
                handleTaskFailure(task, claimOwner, "Bean不支持TaskExecutor接口");
                return;
            }
            TaskExecutor executor = (TaskExecutor) bean;
            Dict ext = Dict.create();
            if (task.getVariable() != null && !task.getVariable().isEmpty() && !task.getVariable().equals("{}")) {
                ext = JsonTool.fromJson(task.getVariable(), Dict.class);
            }
            success = executor.execute(task.getBizId(), ext);
            failureReason = success ? null : "任务执行返回失败";
        } catch (Exception e) {
            log.error("执行任务失败，任务ID: {}", task.getId(), e);
            success = false;
            failureReason = e.getMessage();
        }
        if (success) {
            archiveSuccess(task, claimOwner);
        } else {
            handleTaskFailure(task, claimOwner, failureReason);
        }
    }

    /**
     * 业务成功后归档。归档失败＝基础设施失败：不重调业务、不进错误计数、不触发重试。
     */
    private void archiveSuccess(TaskExecutionQueueDTO task, String claimOwner) {
        try {
            boolean archived = taskExecutionApi.archiveTaskToHistory(task.getId(),
                    TaskExecutionHistoryStateEnum.SUCCESS.getCode(), new Date(), claimOwner);
            if (!archived) {
                log.error("业务已成功但归档未生效（身份已失或行已被接管），任务ID={}：不重调业务，"
                        + "该行将由悬挂清理按存活证据处置", task.getId());
            }
        } catch (Exception e) {
            log.error("业务已成功但归档抛错，任务ID={}：按契约不触发重试、不重调业务", task.getId(), e);
        } finally {
            taskExecutionApi.releaseClaim(task.getId(), claimOwner);
        }
    }

    /**
     * 业务失败：错误计数与状态回写都带领取身份。
     */
    private void handleTaskFailure(TaskExecutionQueueDTO task, String claimOwner, String errorMsg) {
        try {
            int newErrorCount = taskExecutionApi.incrementErrorCount(task.getId());
            if (newErrorCount >= task.getAllowMaxErrorCount()) {
                taskExecutionApi.archiveTaskToHistory(task.getId(),
                        TaskExecutionHistoryStateEnum.FAILED.getCode(), new Date(), claimOwner);
            } else {
                // 队列状态用队列枚举（旧代码此处误用历史枚举，码值巧合相同，本轮改正词汇）
                taskExecutionApi.updateTaskStateByOwner(task.getId(), claimOwner,
                        TaskExecutionQueueStateEnum.FAILED_RETRY.getCode(), errorMsg);
            }
        } catch (Exception e) {
            log.error("失败处置异常，任务ID={}", task.getId(), e);
        } finally {
            taskExecutionApi.releaseClaim(task.getId(), claimOwner);
        }
    }

    /**
     * 业务尚未开始就失败（如线程池拒绝）：状态退回待重试，不计业务错误。
     */
    private void handleNotStarted(TaskExecutionQueueDTO task, String claimOwner, String reason) {
        try {
            taskExecutionApi.updateTaskStateByOwner(task.getId(), claimOwner,
                    TaskExecutionQueueStateEnum.FAILED_RETRY.getCode(), reason);
        } finally {
            taskExecutionApi.releaseClaim(task.getId(), claimOwner);
        }
    }

    /**
     * 处理器取用点：默认按 Bean 名从容器取（不接受用户提交的类名/脚本加载代码）。
     * 独立成方法是为了让"业务成功但归档失败"这类判据可以在单测里真装配一个处理器，
     * 而不是把 Spring 上下文拖进来。
     */
    protected Object resolveBean(String springBeanName) {
        return SpringUtil.getBean(springBeanName);
    }

    /**
     * 失租判定：由统一执行入口按集群租约给出。子类无网关时按未失租处理。
     */
    protected boolean hasLostLease() {
        try {
            TimerExecutionGateway gateway = SpringUtil.getBean(TimerExecutionGateway.class);
            return gateway.isLeaseLost(AopUtils.getTargetClass(this).getSimpleName());
        } catch (Exception e) {
            return false;
        }
    }
}
