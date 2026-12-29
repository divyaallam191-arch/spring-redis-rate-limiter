package com.ratelimiter.apiratelimiter.limiter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "ratelimit.algorithm", havingValue = "fixed", matchIfMissing = true)
public class FixedWindowRateLimiter implements RateLimiter {
    private static final int limit = 5;
    private static final long WINDOW_SECONDS = 60;

    private final StringRedisTemplate redis;

    private static final RedisScript<Long> SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/fixed_window.lua"), Long.class);
    public FixedWindowRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public RateLimitResult check(String id, int limit, int windowSeconds) {
        String key = "rate:" + id;
        long count = redis.execute(SCRIPT, List.of(key), String.valueOf(WINDOW_SECONDS));

        if (count <= limit) {
            return new RateLimitResult(true, 0,limit-count);
        }
        long ttl = redis.getExpire(key, TimeUnit.SECONDS);
        return new RateLimitResult(false, Math.max(1, ttl),0);
    }
}
