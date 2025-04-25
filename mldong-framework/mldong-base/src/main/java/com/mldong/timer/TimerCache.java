package com.mldong.timer;

import com.mldong.cache.base.AbstractRedisCacheOperator;
import org.springframework.data.redis.core.RedisTemplate;

public class TimerCache extends AbstractRedisCacheOperator<TimerModel> {
    public TimerCache(RedisTemplate<String, TimerModel> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "timers:";
    }
}
