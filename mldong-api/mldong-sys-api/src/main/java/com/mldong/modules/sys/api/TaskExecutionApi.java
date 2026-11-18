package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;

import java.util.Date;
import java.util.List;

/**
 * 任务执行接口
 */
public interface TaskExecutionApi {

    /**
     * 添加任务到执行队列
     * @param taskName 任务名称
     * @param springBeanClass Spring Bean类
     * @param bizId 业务ID
     * @param allowMaxErrorCount 允许最大失败次数
     * @param ext 扩展属性
     * @return 任务ID
     */
    Long addTaskToQueue(String taskName, Class<?> springBeanClass, Long bizId,
                       Integer allowMaxErrorCount, Dict ext);

    /**
     * 更新任务状态
     * @param taskId 任务ID
     * @param taskState 任务状态(1:进行时；2：成功；9：执行失败)
     * @param errorReason 错误原因（可选）
     * @return 是否更新成功
     */
    boolean updateTaskState(Long taskId, Integer taskState, String errorReason);

    /**
     * 取消任务
     * @param taskId 任务ID
     * @param cancelReason 取消原因
     * @return
     */
    boolean cancelTask(Long taskId, String cancelReason);
    /**
     * 根据业务ID取消任务
     * @param bizId 业务ID
     * @param cancelReason 错误原因
     * @return
     */
    boolean cancelTaskByBizId(Long bizId, String cancelReason);

    /**
     * 增加任务错误计数
     * @param taskId 任务ID
     * @return 更新后的错误次数
     */
    Integer incrementErrorCount(Long taskId);

    /**
     * 归档已完成任务到历史表
     * @param taskId 任务ID
     * @param finishedState 完成状态（成功或失败）
     * @param finishedTime 完成时间
     * @return 是否归档成功
     */
    boolean archiveTaskToHistory(Long taskId, Integer finishedState, Date finishedTime);

    /**
     * 归档（带领取身份校验版）：身份已易主时不写历史、不删队列行，返回 false。
     * 插历史与移出队列同一事务边界。
     */
    boolean archiveTaskToHistory(Long taskId, Integer finishedState, Date finishedTime, String owner);

    /**
     * 从历史归档恢复任务到执行队列
     * @param historyId 历史任务ID
     * @param newAllowMaxErrorCount 新的允许最大失败次数（可选，如果为null则使用原值）
     * @return 新创建的任务ID
     */
    Long restoreTaskFromHistory(Long historyId, Integer newAllowMaxErrorCount);

    /**
     * 获取待执行任务列表
     * @param springBeanClass Spring Bean类
     * @param count 获取数量
     * @return 待执行任务列表
     */
    List<TaskExecutionQueueDTO> getPendingTasks(Class<?> springBeanClass, Integer count);
    /**
     * 重置悬挂的任务（长时间处于执行中状态的任务）
     * @param maxExecutionDurationMinutes 最大执行持续时间（分钟），超过此时间的任务被视为悬挂
     * @return 重置的任务数量
     */
    int resetHangingTasks(int maxExecutionDurationMinutes);

    // ==================== 基础调度契约 2026-11-19：队列正确性 ====================
    // 旧 updateTaskState(id, state) 只按 id 更新，不构成"领取成功"的证据；消费者必须改用
    // claimTask/updateTaskStateByOwner 这对方法：领取带旧状态条件并检查受影响行数，
    // 回写校验本次领取身份（零新增列：身份在 Redis 租约键，DB 侧靠旧状态条件＋latest_execution_time）。

    /**
     * 条件领取一条待执行记录：仅 0(未开始)/9(失败-待重试) 可领，且需抢到本次领取身份。
     *
     * @param taskId 队列记录 id
     * @param owner  本次领取身份令牌（调用方生成，唯一）
     * @return true＝本次领取成功（可调用 handler）；false＝未领取（他人已领、状态不符或身份未建立），
     *         <b>未领取不得调用 handler</b>
     */
    boolean claimTask(Long taskId, String owner);

    /**
     * 续租领取身份（长任务必须续；失租后停止领取后续工作）。
     * @return true＝仍持有；false＝已失租（过期或被悬挂清理接管）
     */
    boolean renewClaim(Long taskId, String owner, int seconds);

    /**
     * 按领取身份回写状态：身份不匹配（已被接管）不写，返回 false。
     */
    boolean updateTaskStateByOwner(Long taskId, String owner, Integer taskState, String errorReason);

    /**
     * 释放领取身份（成功/失败归档之后调用；异常路径也要释放，否则要等租约自然过期）。
     */
    void releaseClaim(Long taskId, String owner);

    /**
     * 该记录当前是否有存活的领取者（悬挂判定的存活证据，不再只看 latest_execution_time）。
     */
    boolean isClaimAlive(Long taskId);
}
