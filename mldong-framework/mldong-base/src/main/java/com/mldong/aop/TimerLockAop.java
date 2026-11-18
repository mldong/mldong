package com.mldong.aop;

import cn.hutool.core.util.StrUtil;
import com.mldong.annotation.TimerLock;
import com.mldong.util.RedisUtil;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Deque;
import java.util.LinkedList;
import java.util.concurrent.TimeUnit;

/**
 *  定时任务锁
 * <p>2026-11-19 调度契约：加锁写入唯一持有者，释放按持有者比较——
 * 旧执行超过租期后新执行已换锁，旧执行不得删掉新持有者的锁（方案 §4.4.2）。</p>
 * @author mldong
 * @date 2022/6/2
 */
@Aspect
@Order(120)
@Slf4j
@Component
public class TimerLockAop {

    /** 同线程嵌套加锁的持有者栈（不同 name 的锁可嵌套）。 */
    private static final ThreadLocal<Deque<String>> OWNERS = ThreadLocal.withInitial(LinkedList::new);

    /**
     * 定时任务切入点
     */
    @Pointcut("@annotation(com.mldong.annotation.TimerLock)")
    private void getTimerLockPointCut() {
    }

    @Around(value = "getTimerLockPointCut() && @annotation(timerLock)", argNames = "proceedingJoinPoint,timerLock")
    public Object doAction(ProceedingJoinPoint proceedingJoinPoint, TimerLock timerLock) throws Throwable {
        String key = "TimerLock:" + timerLock.name();
        String owner = StrUtil.uuid();
        boolean acquired = RedisUtil.lock(key, owner, timerLock.autoReleaseTime(), timerLock.timeUnit());
        if (!acquired) {
            // 竞争失败不得伪装成已执行：这里跳过并留痕，调用方拿不到"成功执行"的结论
            log.info("定时任务锁未获取，跳过本次执行：{}（持有者={}）", key, RedisUtil.getLockOwner(key));
            return null;
        }
        OWNERS.get().push(owner);
        try {
            return proceedingJoinPoint.proceed();
        } finally {
            String current = OWNERS.get().isEmpty() ? null : OWNERS.get().pop();
            if (OWNERS.get().isEmpty()) {
                OWNERS.remove();
            }
            if (current != null && !RedisUtil.releaseLock(key, current)) {
                log.warn("定时任务锁已易主，本次不释放：{}", key);
            }
        }
    }
}
