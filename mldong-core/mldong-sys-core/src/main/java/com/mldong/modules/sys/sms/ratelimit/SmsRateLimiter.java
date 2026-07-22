package com.mldong.modules.sys.sms.ratelimit;

import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.enums.SmsErrorCodeEnum;
import com.mldong.modules.sys.sms.config.SmsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 短信限流器(基于 Redis INCR + EXPIRE)
 * <p>
 * 4 个维度独立计数,任一超限即抛 {@link SmsErrorCodeEnum#RATE_LIMIT_EXCEEDED}:
 * <ul>
 *   <li>同手机号 1 分钟内</li>
 *   <li>同手机号 1 小时内</li>
 *   <li>同手机号 1 天内</li>
 *   <li>同 IP 1 分钟内</li>
 * </ul>
 *
 * <p>key 格式:</p>
 * <ul>
 *   <li>{@code sms:rate:phone:{phone}:1min} (TTL 60s)</li>
 *   <li>{@code sms:rate:phone:{phone}:1hour} (TTL 3600s)</li>
 *   <li>{@code sms:rate:phone:{phone}:1day} (TTL 86400s)</li>
 *   <li>{@code sms:rate:ip:{ip}:1min} (TTL 60s)</li>
 * </ul>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmsRateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final SmsProperties smsProperties;

    /**
     * 限流检查(同时检查手机号 + IP)
     *
     * @param phone 手机号
     * @param ip    客户端 IP(可空,空时跳过 IP 维度)
     * @throws ServiceException 99990803 限流超出
     */
    public void check(String phone, String ip) {
        // 1. 手机号三维度
        checkCounter(buildPhoneKey(phone, "1min"), smsProperties.getRatelimitPhone1Min(), Duration.ofSeconds(60), "手机号1分钟");
        checkCounter(buildPhoneKey(phone, "1hour"), smsProperties.getRatelimitPhone1Hour(), Duration.ofHours(1), "手机号1小时");
        checkCounter(buildPhoneKey(phone, "1day"), smsProperties.getRatelimitPhone1Day(), Duration.ofDays(1), "手机号1天");

        // 2. IP 维度(ip 为空时跳过)
        if (ip != null && !ip.isEmpty()) {
            checkCounter(buildIpKey(ip, "1min"), smsProperties.getRatelimitIp1Min(), Duration.ofSeconds(60), "IP 1分钟");
        }
    }

    /**
     * 通用计数器:首次 INCR 时设置 TTL
     */
    private void checkCounter(String key, int limit, Duration ttl, String dimLabel) {
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, ttl);
        }
        if (count != null && count > limit) {
            log.warn("[SmsRateLimit] 触发限流 dim={} key={} count={} limit={}", dimLabel, key, count, limit);
            throw new ServiceException(SmsErrorCodeEnum.RATE_LIMIT_EXCEEDED);
        }
    }

    private String buildPhoneKey(String phone, String window) {
        return "sms:rate:phone:" + phone + ":" + window;
    }

    private String buildIpKey(String ip, String window) {
        return "sms:rate:ip:" + ip + ":" + window;
    }
}