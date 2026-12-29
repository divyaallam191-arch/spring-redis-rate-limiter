package com.ratelimiter.apiratelimiter.limiter;

public record RateLimitResult(boolean allowed,long retryAfterSeconds,long remaining) {
}
