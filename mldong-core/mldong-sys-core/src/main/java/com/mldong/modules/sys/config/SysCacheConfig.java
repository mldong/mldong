package com.mldong.modules.sys.config;

import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.cache.DictCache;
import com.mldong.modules.sys.cache.SmsTemplateCache;
import com.mldong.modules.sys.entity.SmsTemplate;
import com.mldong.redis.FastJson2JsonRedisSerializer;
import com.mldong.sse.SseCache;
import com.mldong.sse.SseModel;
import com.mldong.timer.TimerCache;
import com.mldong.timer.TimerModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * @author mldong
 * @date 2023/7/26
 */
@Configuration
public class SysCacheConfig {
    /**
     * 缓存商品单位
     *
     */
    @Bean
    public DictCache dictCache(RedisTemplate<String, DictModel> redisTemplate) {
        return new DictCache(redisTemplate);
    }
    @Bean
    public RedisTemplate<String,  DictModel> dictCacheRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String,  DictModel> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(DictModel.class));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
    /**
     * 缓存定时任务
     *
     */
    @Bean
    public TimerCache timerCache(RedisTemplate<String, TimerModel> redisTemplate) {
        return new TimerCache(redisTemplate);
    }
    @Bean
    public RedisTemplate<String,  TimerModel> timerCacheRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String,  TimerModel> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(TimerModel.class));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
    /**
     * 缓存sse
     *
     */
    @Bean
    public SseCache sseCache(RedisTemplate<String, SseModel> redisTemplate) {
        return new SseCache(redisTemplate);
    }
    @Bean
    public RedisTemplate<String,  SseModel> sseCacheRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String,  SseModel> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(SseModel.class));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
    /**
     * 缓存短信模板
     */
    @Bean
    public SmsTemplateCache smsTemplateCache(RedisTemplate<String, SmsTemplate> redisTemplate) {
        return new SmsTemplateCache(redisTemplate);
    }
    @Bean
    public RedisTemplate<String, SmsTemplate> smsTemplateRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String, SmsTemplate> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(SmsTemplate.class));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
}
