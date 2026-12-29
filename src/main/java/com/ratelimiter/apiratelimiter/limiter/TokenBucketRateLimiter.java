package com.ratelimiter.apiratelimiter.limiter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "ratelimit.algorithm", havingValue = "token")
public class TokenBucketRateLimiter implements RateLimiter {
    private static final RedisScript<List> SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/token_bucket.lua"), List.class);

    private final StringRedisTemplate redis;

    public TokenBucketRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public RateLimitResult check(String id, int limit, int windowSeconds) {
        String key = "bucket:" + id;
        String refillMs = String.valueOf(windowSeconds * 1000L / limit);
        List<Long> reply = redis.execute(SCRIPT, List.of(key), String.valueOf(limit), refillMs);
        return new RateLimitResult(reply.get(0) == 1, reply.get(1),reply.get(2));

    }
}
