package com.mldong.modules.sys.cache;

import com.mldong.cache.base.AbstractRedisCacheOperator;
import com.mldong.modules.sys.entity.SmsTemplate;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * 短信模板缓存（基于 Redis）
 * <p>
 * key 格式：{@code sms:template:{bizType}:{provider}}
 * 缓存 TTL 由调用方在 put 时传入（参考 sys_config.SMS_TEMPLATE_CACHE_SECONDS）
 * </p>
 * <p>
 * 注：本类不用 {@code @Component}，由 {@code SysCacheConfig} 显式 @Bean 注册，
 * 以便显式注入 {@code RedisTemplate<String, SmsTemplate>}。
 * </p>
 *
 * @author mldong
 * @date 2026-07-22
 */
public class SmsTemplateCache extends AbstractRedisCacheOperator<SmsTemplate> {
    public SmsTemplateCache(RedisTemplate<String, SmsTemplate> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "sms:template:";
    }

    /**
     * 业务层调用便捷方法：拼出完整缓存 key
     *
     * @param bizType  业务类型
     * @param provider 厂商
     * @return 缓存 key（不含 cacheKeyPrefix 前缀）
     */
    public String keyOf(Integer bizType, String provider) {
        return bizType + ":" + provider;
    }
}