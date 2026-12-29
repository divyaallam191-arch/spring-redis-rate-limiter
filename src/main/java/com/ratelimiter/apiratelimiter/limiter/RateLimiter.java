package com.ratelimiter.apiratelimiter.limiter;

public interface RateLimiter {
    RateLimitResult check(String id, int limit, int windowSeconds);
}
