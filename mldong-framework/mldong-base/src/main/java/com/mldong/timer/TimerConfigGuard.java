package com.mldong.timer;

import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import com.mldong.util.RedisUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 同任务管理操作串行守卫（基础调度契约 2026-11-19，方案 §3.3.2）。
 *
 * <p>共享配置是权威：同任务的 update/reset/start/stop 必须基于有效版本写入，冲突明确反馈。
 * 这里用带唯一持有者的短租约把"读配置→写配置→重排"这一小段串行化——不是靠等待长时间 action 结束。</p>
 *
 * <p>独立成一个组件的第二个理由：让管理语义的单测可以替换这层，不必为静态 Redis 工具起 Spring 上下文。</p>
 */
@Slf4j
@Component
public class TimerConfigGuard {

    private static final int LOCK_SECONDS = 20;

    /**
     * @param cacheKey 管理缓存/调度标识
     * @return 业务操作结果；取不到锁时明确抛业务异常（不静默排队、不假装已生效）
     */
    public <T> T underLock(String cacheKey, Supplier<T> operation) {
        String key = "TimerMgr:" + cacheKey;
        String owner = UUID.randomUUID().toString();
        if (!RedisUtil.lock(key, owner, LOCK_SECONDS, TimeUnit.SECONDS)) {
            ServiceException.throwBiz(99999999, "任务 " + cacheKey
                    + " 的管理操作正在进行（配置版本冲突），请重新加载后重试");
        }
        try {
            return operation.get();
        } finally {
            if (!RedisUtil.releaseLock(key, owner)) {
                log.warn("任务 {} 管理锁已易主，本次不释放（不覆盖新持有者）", cacheKey);
            }
        }
    }

    /** 仅用于测试与诊断：当前是否有管理操作在持锁。 */
    public boolean isLocked(String cacheKey) {
        return StrUtil.isNotEmpty(RedisUtil.getLockOwner("TimerMgr:" + cacheKey));
    }
}
