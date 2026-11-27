package com.mldong.util;

import cn.hutool.core.date.DateUnit;
import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.cache.CacheOperator;
import com.mldong.context.constant.ConstantContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Redis锁工具
 * @author mldong
 */
@Slf4j
public class RedisUtil {

    /**
     * 加锁
     * @param key
     * @param value
     * @param timeout 超时自动释放
     * @param timeUnit 单位
     */
    public static boolean lock(String key, String value, int timeout, TimeUnit timeUnit){
        Boolean b = false;
        RedisTemplate redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        String cacheKeyPrefix = ConstantContextHolder.getCacheKeyPrefix();
        // setIfAbsent说明：
        // 如果为空就set值，并返回1
        // 如果存在(不为空)不进行操作，并返回0
        if(timeout <=0) {
            b = redisTemplate.opsForValue().setIfAbsent(cacheKeyPrefix+key, value);
        } else {
            b = redisTemplate.opsForValue().setIfAbsent(cacheKeyPrefix+key, value, timeout, timeUnit);
        }
        if(b){
            log.debug("lock success!");
        }else{
            log.debug("lock err!");
        }
        return b;
    }
    /**
     * 释放锁
     * @param key
     */
    public static void releaseLock(String key){
        String cacheKeyPrefix = ConstantContextHolder.getCacheKeyPrefix();
        RedisTemplate redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        redisTemplate.delete(cacheKeyPrefix+key);
        log.debug("releaseLock success!");
    }

    /**
     * 按持有者释放锁：只有 value 仍等于本次持有者才删除。
     * 旧执行超时后新执行已换锁时，本方法不会删掉新持有者的锁（2026-11-19 调度契约）。
     * @return true=确实由本持有者释放；false=锁已易主或不存在（未误删）
     */
    public static boolean releaseLock(String key, String owner){
        return compareAndOperate(key, owner, "DEL") > 0;
    }

    /**
     * 按持有者续租：只有本持有者在位才延长 TTL。旧持有者不得续租新锁。
     * @return true=续租成功；false=已失租
     */
    public static boolean renewLock(String key, String owner, int timeout, TimeUnit timeUnit){
        return compareAndOperate(key, owner, "PEXPIRE:" + timeUnit.toMillis(timeout)) > 0;
    }

    /**
     * 当前锁持有者（不存在返回 null）。悬挂清理用它做存活证据。
     */
    public static String getLockOwner(String key){
        String cacheKeyPrefix = ConstantContextHolder.getCacheKeyPrefix();
        RedisTemplate redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        Object value = redisTemplate.opsForValue().get(cacheKeyPrefix + key);
        return value == null ? null : value.toString();
    }

    /**
     * GET 与判定同桶执行的 CAS 族脚本：持有者相符才动作，返回受影响数（1/0）。
     * 用 RedisCallback 直发字节，绕开模板的 value 序列化器（FastJson 会把参数改成带引号的串）。
     */
    private static long compareAndOperate(String key, String owner, String operation) {
        if (StrUtil.isEmpty(owner)) {
            return 0;
        }
        String cacheKeyPrefix = ConstantContextHolder.getCacheKeyPrefix();
        String fullKey = cacheKeyPrefix + key;
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then "
                + "if ARGV[2] == 'DEL' then return redis.call('del', KEYS[1]) end "
                + "return redis.call('pexpire', KEYS[1], tonumber(ARGV[2])) end return 0";
        String operationArg = operation.startsWith("PEXPIRE:") ? operation.substring(8) : operation;
        RedisTemplate redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        Object result = redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<Long>) connection ->
                connection.eval(script.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        org.springframework.data.redis.connection.ReturnType.INTEGER, 1,
                        fullKey.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        owner.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        operationArg.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return result instanceof Long ? (Long) result : 0L;
    }

    /**
     * 延迟双删
     * @param cacheOperator 缓存操作类
     * @param function 删除前执行方法
     * @param object 入参
     * @param idKey
     * @param millis 延时时间-毫秒
     */
    public static <T,R,M> R delayedDoubleRemove(CacheOperator<M> cacheOperator, Function<T,R> function, T object, String idKey, long millis) {
        List<String> keys = new ArrayList<>();
        // 列表处理
        if(object instanceof Iterable<?>){
            for (Object next : (Iterable<?>) object) {
                keys.add(StrUtil.toString(ReflectUtil.getFieldValue(next,idKey)));
            }
        } else if(object instanceof Iterator){
            Iterator iterator = (Iterator) object;
            while (iterator.hasNext()) {
                Object next = iterator.next();
                keys.add(StrUtil.toString(ReflectUtil.getFieldValue(next,idKey)));
            }
        } else {
            keys.add(StrUtil.toString(ReflectUtil.getFieldValue(object,idKey)));
        }
        String [] keyArr = keys.toArray(new String[]{});
        // 先删除
        cacheOperator.remove(keyArr);
        // 再更新
        R res = function.apply(object);
        // 异步再延时删除
        ThreadUtil.execAsync(()->{
            ThreadUtil.safeSleep(millis);
            cacheOperator.remove(keyArr);
        });
        return res;
    }
    /**
     * 延迟双删
     * @param cacheOperator 缓存操作类
     * @param function 删除前执行方法
     * @param object 入参
     * @param idKey
     */
    public static <T,R,M> R delayedDoubleRemove(CacheOperator<M> cacheOperator, Function<T,R> function, T object, String idKey) {
        return delayedDoubleRemove(cacheOperator,function,object,idKey,DateUnit.SECOND.getMillis()*5);
    }
    /**
     * 延迟双删
     * @param cacheOperator 缓存操作类
     * @param function 删除前执行方法
     * @param object 入参
     */
    public static <T,R,M> R delayedDoubleRemove(CacheOperator<M> cacheOperator, Function<T,R> function, T object) {
        // 异步再延时5s删除
        return delayedDoubleRemove(cacheOperator,function,object,"id",DateUnit.SECOND.getMillis()*5);
    }
}
