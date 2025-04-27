package com.mldong.sse;

import com.mldong.cache.base.AbstractRedisCacheOperator;
import org.springframework.data.redis.core.RedisTemplate;

public class SseCache extends AbstractRedisCacheOperator<SseModel> {
    public SseCache(RedisTemplate<String, SseModel> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "sse:";
    }
}
