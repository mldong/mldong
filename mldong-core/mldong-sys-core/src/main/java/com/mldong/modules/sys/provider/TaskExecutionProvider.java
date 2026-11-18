package com.mldong.modules.sys.provider;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.sys.entity.TaskExecutionHistory;
import com.mldong.modules.sys.entity.TaskExecutionQueue;
import com.mldong.modules.sys.enums.TaskExecutionHistoryStateEnum;
import com.mldong.modules.sys.enums.TaskExecutionQueueStateEnum;
import com.mldong.modules.sys.mapper.TaskExecutionHistoryMapper;
import com.mldong.modules.sys.mapper.TaskExecutionQueueMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class TaskExecutionProvider implements TaskExecutionApi {
    private final TaskExecutionQueueMapper taskExecutionQueueMapper;
    private final TaskExecutionHistoryMapper taskExecutionHistoryMapper;
    private final StringRedisTemplate stringRedisTemplate;

    /** 领取身份键（应用命名空间 + 记录 id）；租约时长见 claimTtlSeconds，零新增列。 */
    private static final String CLAIM_KEY = "TimerQueueClaim:";
    private static final String RESTORE_KEY = "TimerQueueRestore:";
    private static final int claimTtlSeconds = 900;

    private String namespace() {
        try {
            return com.mldong.context.constant.ConstantContextHolder.getCacheKeyPrefix();
        } catch (Exception e) {
            // 无容器环境（纯单测）退化为固定段；生产路径不会走到这里
            return "unit-test:";
        }
    }

    private String claimKeyOf(Long taskId) {
        return namespace() + CLAIM_KEY + taskId;
    }

    private Long casClaim(Long taskId, String owner, String operation) {
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then "
                + "if ARGV[2] == 'DEL' then return redis.call('del', KEYS[1]) end "
                + "return redis.call('pexpire', KEYS[1], tonumber(ARGV[2])) end return 0";
        org.springframework.data.redis.core.script.DefaultRedisScript<Long> redisScript =
                new org.springframework.data.redis.core.script.DefaultRedisScript<>(script, Long.class);
        Object arg = "DEL".equals(operation) ? operation : String.valueOf(claimTtlSeconds * 1000L);
        return stringRedisTemplate.execute(redisScript,
                java.util.Collections.singletonList(claimKeyOf(taskId)), owner, arg);
    }

    @Override
    public Long addTaskToQueue(String taskName, Class<?> springBeanClass, Long bizId, Integer allowMaxErrorCount, Dict ext) {
        TaskExecutionQueue queue = new TaskExecutionQueue();
        queue.setTaskName(taskName);
        String springBeanName = springBeanClass.getSimpleName();
        queue.setSpringBeanName(StrUtil.lowerFirst(springBeanName));
        queue.setBizId(bizId);
        queue.setAllowMaxErrorCount(allowMaxErrorCount);
        queue.setTaskState(TaskExecutionQueueStateEnum.NOT_STARTED.getCode());
        queue.setErrorCount(0);
        // 确保 variable 字段始终有默认值
        if (ext != null && !ext.isEmpty()) {
            queue.setVariable(JSONUtil.toJsonStr(ext));
        } else {
            queue.setVariable("{}"); // 默认空JSON对象
        }
        taskExecutionQueueMapper.insert(queue);
        return queue.getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean updateTaskState(Long taskId, Integer taskState, String errorReason) {
        TaskExecutionQueue queue = new TaskExecutionQueue();
        queue.setId(taskId);
        queue.setTaskState(taskState);
        if (errorReason != null) {
            queue.setErrorReason(errorReason);
        }
        queue.setLatestExecutionTime(new Date());
        return taskExecutionQueueMapper.updateById(queue) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTask(Long taskId, String cancelReason) {
        // 查询待执行任务
        TaskExecutionQueue queue = taskExecutionQueueMapper.selectById(taskId);
        if (queue == null) {
            return false;
        }

        // 创建历史记录
        TaskExecutionHistory history = new TaskExecutionHistory();
        history.setId(queue.getId());
        history.setTaskName(queue.getTaskName());
        history.setSpringBeanName(queue.getSpringBeanName());
        history.setBizId(queue.getBizId());
        history.setTaskState(TaskExecutionHistoryStateEnum.CANCELLED.getCode()); // 设置为取消状态
        history.setFinishedTime(new Date());
        history.setAllowMaxErrorCount(queue.getAllowMaxErrorCount());
        history.setErrorCount(queue.getErrorCount());
        history.setErrorReason(cancelReason); // 记录取消原因
        // 确保 variable 字段始终有默认值
        if (queue.getVariable() != null && !queue.getVariable().isEmpty()) {
            history.setVariable(queue.getVariable());
        } else {
            history.setVariable("{}");
        }
        history.setCreateTime(queue.getCreateTime());
        history.setCreateUser(queue.getCreateUser());
        history.setUpdateTime(new Date());

        // 插入历史记录
        int result = taskExecutionHistoryMapper.insert(history);

        // 删除队列中的任务
        taskExecutionQueueMapper.deleteById(taskId);

        return result > 0;
    }


    @Override
    public boolean cancelTaskByBizId(Long bizId, String cancelReason) {
        List<TaskExecutionQueue> queues = taskExecutionQueueMapper.selectList(
                Wrappers.lambdaQuery(TaskExecutionQueue.class)
                        .eq(TaskExecutionQueue::getBizId, bizId)
        );
        if (!queues.isEmpty()) {
            for (TaskExecutionQueue queue : queues) {
                cancelTask(queue.getId(), cancelReason);
            }
            return true;
        }
        return false;
    }

    @Override
    public Integer incrementErrorCount(Long taskId) {
        TaskExecutionQueue queue = taskExecutionQueueMapper.selectById(taskId);
        if (queue != null) {
            int newErrorCount = queue.getErrorCount() + 1;
            queue.setErrorCount(newErrorCount);
            taskExecutionQueueMapper.updateById(queue);
            return newErrorCount;
        }
        return 0;
    }

    @Override
    public boolean archiveTaskToHistory(Long taskId, Integer finishedState, Date finishedTime) {
        return archiveTaskToHistory(taskId, finishedState, finishedTime, null);
    }

    /**
     * 归档＝插历史 + 移出队列，同一事务边界；带领取身份时先校验身份再写。
     * <p>业务成功后的归档失败由调用方单独处置，不得回落到"业务失败"计数路径（方案 §5.2）。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean archiveTaskToHistory(Long taskId, Integer finishedState, Date finishedTime, String owner) {
        if (owner != null && !isClaimOwner(taskId, owner)) {
            log.warn("归档被拒：任务 {} 的领取身份已易主，本次不写队列/历史", taskId);
            return false;
        }
        // 查询待执行任务
        TaskExecutionQueue queue = taskExecutionQueueMapper.selectById(taskId);
        if (queue == null) {
            return false;
        }

        // 创建历史记录
        TaskExecutionHistory history = new TaskExecutionHistory();
        history.setId(queue.getId());
        history.setTaskName(queue.getTaskName());
        history.setSpringBeanName(queue.getSpringBeanName());
        history.setBizId(queue.getBizId());
        history.setTaskState(finishedState);
        history.setFinishedTime(finishedTime);
        history.setAllowMaxErrorCount(queue.getAllowMaxErrorCount());
        history.setErrorCount(queue.getErrorCount());
        history.setErrorReason(queue.getErrorReason());
        // 确保 variable 字段始终有默认值
        if (queue.getVariable() != null && !queue.getVariable().isEmpty()) {
            history.setVariable(queue.getVariable());
        } else {
            history.setVariable("{}");
        }
        history.setCreateTime(queue.getCreateTime());
        history.setCreateUser(queue.getCreateUser());
        history.setUpdateTime(new Date());

        // 插入历史记录
        int result = taskExecutionHistoryMapper.insert(history);

        // 删除队列中的任务
        taskExecutionQueueMapper.deleteById(taskId);

        return result > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long restoreTaskFromHistory(Long historyId, Integer newAllowMaxErrorCount) {
        // 查询历史记录
        TaskExecutionHistory history = taskExecutionHistoryMapper.selectById(historyId);
        if (history == null) {
            return null;
        }

        // 幂等一：队列里已有同一份工作（同处理器+同业务+同可重放参数）⇒ 直接返回既有行，不再补一份
        TaskExecutionQueue existing = taskExecutionQueueMapper.selectOne(
                Wrappers.lambdaQuery(TaskExecutionQueue.class)
                        .eq(TaskExecutionQueue::getSpringBeanName, history.getSpringBeanName())
                        .eq(TaskExecutionQueue::getBizId, history.getBizId())
                        .eq(TaskExecutionQueue::getVariable, history.getVariable())
                        .orderByAsc(TaskExecutionQueue::getId)
                        .last("limit 1"));
        if (existing != null) {
            log.info("历史 {} 的工作已在队列中（队列 id={}），恢复不生成第二份", historyId, existing.getId());
            return existing.getId();
        }
        // 幂等二：并发同抢时的短窗口（两笔请求同时越过"一"）——抢到闸门者才写入
        String gateKey = namespace() + RESTORE_KEY + historyId;
        String gateOwner = java.util.UUID.randomUUID().toString();
        Boolean fresh = stringRedisTemplate.opsForValue()
                .setIfAbsent(gateKey, gateOwner, 60, java.util.concurrent.TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(fresh)) {
            com.mldong.exception.ServiceException.throwBiz(99999999,
                    "该历史正在被恢复，请稍后重试（并发/重复恢复不生成多份）");
        }

        // 创建新的待执行任务
        TaskExecutionQueue queue = new TaskExecutionQueue();
        queue.setTaskName(history.getTaskName());
        queue.setSpringBeanName(history.getSpringBeanName());
        queue.setBizId(history.getBizId());
        queue.setAllowMaxErrorCount(newAllowMaxErrorCount != null ? newAllowMaxErrorCount : history.getAllowMaxErrorCount());
        queue.setTaskState(TaskExecutionQueueStateEnum.NOT_STARTED.getCode());
        queue.setErrorCount(0);
        queue.setErrorReason(null);
        // 确保 variable 字段始终有默认值
        if (history.getVariable() != null && !history.getVariable().isEmpty()) {
            queue.setVariable(history.getVariable());
        } else {
            queue.setVariable("{}");
        }
        queue.setCreateTime(history.getCreateTime());
        queue.setCreateUser(history.getCreateUser());
        queue.setUpdateTime(new Date());

        // 插入到队列中
        taskExecutionQueueMapper.insert(queue);

        return queue.getId();
    }

    @Override
    public List<TaskExecutionQueueDTO> getPendingTasks(Class<?> springBeanClass, Integer count) {
        LambdaQueryWrapper<TaskExecutionQueue> queryWrapper = new LambdaQueryWrapper<>();
        if(springBeanClass != null){
            String springBeanName = springBeanClass.getSimpleName();
            queryWrapper.eq(TaskExecutionQueue::getSpringBeanName, springBeanName);
        }
        queryWrapper.in(TaskExecutionQueue::getTaskState,
                TaskExecutionQueueStateEnum.NOT_STARTED.getCode(),
                TaskExecutionQueueStateEnum.FAILED_RETRY.getCode());
        queryWrapper.orderByAsc(TaskExecutionQueue::getId);
        IPage<TaskExecutionQueue> page = taskExecutionQueueMapper.selectPage(new Page<>(1, count, false), queryWrapper);
        return BeanUtil.copyToList(page.getRecords(), TaskExecutionQueueDTO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int resetHangingTasks(int maxExecutionDurationMinutes) {
        LocalDateTime timeoutTime = LocalDateTime.now().minusMinutes(maxExecutionDurationMinutes);
        Date timeoutDate = Date.from(timeoutTime.atZone(ZoneId.systemDefault()).toInstant());

        LambdaQueryWrapper<TaskExecutionQueue> queryWrapper = Wrappers.lambdaQuery(TaskExecutionQueue.class)
                .eq(TaskExecutionQueue::getTaskState, TaskExecutionQueueStateEnum.EXECUTING.getCode())
                .lt(TaskExecutionQueue::getLatestExecutionTime, timeoutDate);

        List<TaskExecutionQueue> hangingTasks = taskExecutionQueueMapper.selectList(queryWrapper);

        int resetCount = 0;
        Date now = new Date();

        for (TaskExecutionQueue task : hangingTasks) {
            // 存活证据：仍持有领取租约的执行不得被抢回（只看旧执行时间会误杀在途长任务）
            if (isClaimAlive(task.getId())) {
                continue;
            }
            if (task.getErrorCount() < task.getAllowMaxErrorCount()) {
                // 重置不增加错误计数：悬挂是部署事件，不是业务失败
                task.setTaskState(TaskExecutionQueueStateEnum.FAILED_RETRY.getCode());
                task.setErrorReason(String.format("任务超时重置：上次执行时间超过%d分钟且无存活领取者，"
                        + "可能由于服务重启导致任务中断", maxExecutionDurationMinutes));
                task.setUpdateTime(now);
                taskExecutionQueueMapper.updateById(task);
                resetCount++;
            } else {
                archiveTaskToHistory(task.getId(), TaskExecutionHistoryStateEnum.FAILED.getCode(), now);
            }
        }

        return resetCount;
    }

    // ==================== 基础调度契约 2026-11-19：领取/身份/存活 ====================

    /**
     * 条件领取：先建身份租约（Redis SETNX），再做带旧状态条件的 UPDATE 并检查受影响行数。
     * 任一步不成功都回滚身份——未领取成功绝不调用 handler（Python/NestJS 现状病灶的反面）。
     */
    @Override
    public boolean claimTask(Long taskId, String owner) {
        if (taskId == null || owner == null) {
            return false;
        }
        Boolean held = stringRedisTemplate.opsForValue().setIfAbsent(claimKeyOf(taskId), owner,
                claimTtlSeconds, java.util.concurrent.TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(held)) {
            return false;
        }
        int rows;
        try {
            TaskExecutionQueue set = new TaskExecutionQueue();
            set.setTaskState(TaskExecutionQueueStateEnum.EXECUTING.getCode());
            set.setLatestExecutionTime(new Date());
            rows = taskExecutionQueueMapper.update(set, Wrappers.lambdaUpdate(TaskExecutionQueue.class)
                    .eq(TaskExecutionQueue::getId, taskId)
                    .in(TaskExecutionQueue::getTaskState,
                            TaskExecutionQueueStateEnum.NOT_STARTED.getCode(),
                            TaskExecutionQueueStateEnum.FAILED_RETRY.getCode()));
        } catch (RuntimeException e) {
            casClaim(taskId, owner, "DEL");
            throw e;
        }
        if (rows != 1) {
            casClaim(taskId, owner, "DEL");
            log.debug("任务 {} 未被本次领取（受影响行数={}，状态已被他人切换）", taskId, rows);
            return false;
        }
        return true;
    }

    @Override
    public boolean renewClaim(Long taskId, String owner, int seconds) {
        if (taskId == null || owner == null) {
            return false;
        }
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then "
                + "return redis.call('pexpire', KEYS[1], tonumber(ARGV[2])) end return 0";
        org.springframework.data.redis.core.script.DefaultRedisScript<Long> redisScript =
                new org.springframework.data.redis.core.script.DefaultRedisScript<>(script, Long.class);
        Long ok = stringRedisTemplate.execute(redisScript,
                java.util.Collections.singletonList(claimKeyOf(taskId)), owner, String.valueOf(seconds * 1000L));
        return ok != null && ok > 0;
    }

    @Override
    public boolean updateTaskStateByOwner(Long taskId, String owner, Integer taskState, String errorReason) {
        if (!isClaimOwner(taskId, owner)) {
            log.warn("任务 {} 状态回写被拒：领取身份已失（不覆盖新领取者的状态）", taskId);
            return false;
        }
        TaskExecutionQueue set = new TaskExecutionQueue();
        set.setTaskState(taskState);
        if (errorReason != null) {
            set.setErrorReason(errorReason);
        }
        set.setLatestExecutionTime(new Date());
        int rows = taskExecutionQueueMapper.update(set, Wrappers.lambdaUpdate(TaskExecutionQueue.class)
                .eq(TaskExecutionQueue::getId, taskId)
                .eq(TaskExecutionQueue::getTaskState, TaskExecutionQueueStateEnum.EXECUTING.getCode()));
        return rows == 1;
    }

    @Override
    public void releaseClaim(Long taskId, String owner) {
        casClaim(taskId, owner, "DEL");
    }

    @Override
    public boolean isClaimAlive(Long taskId) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(claimKeyOf(taskId)));
    }

    private boolean isClaimOwner(Long taskId, String owner) {
        if (owner == null) {
            return true;
        }
        String current = stringRedisTemplate.opsForValue().get(claimKeyOf(taskId));
        return owner.equals(current);
    }
}
