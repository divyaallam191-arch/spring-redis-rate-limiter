package com.ratelimiter.apiratelimiter.interceptor;

import com.ratelimiter.apiratelimiter.annotation.RateLimit;
import com.ratelimiter.apiratelimiter.config.ApiKeyProperties;
import com.ratelimiter.apiratelimiter.limiter.RateLimitResult;
import com.ratelimiter.apiratelimiter.limiter.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
    private final RateLimiter limiter;
    private final ApiKeyProperties apiKeys;
    private final MeterRegistry metrics;
    public RateLimitInterceptor(RateLimiter limiter,ApiKeyProperties apiKeys,MeterRegistry metrics) {
        this.limiter = limiter;
        this.apiKeys = apiKeys;
        this.metrics = metrics;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        if (!(handler instanceof HandlerMethod method)) return true;

        RateLimit rule = method.getMethodAnnotation(RateLimit.class);
        if (rule == null) return true;
        if (rule.limit() <= 0 || rule.windowSeconds() <= 0|| rule.limit() > rule.windowSeconds() * 1000L) {
            throw new IllegalStateException(
                    "@RateLimit on " + method.getShortLogMessage()
                            + " needs limit and windowSeconds above 0");
        }
        String user = apiKeys.findClient(req.getHeader("X-API-Key"));
        if (user == null) {
            res.setStatus(401);
            return false;
        }
        String id = user + ":" + method.getBeanType().getSimpleName()
                + "." + method.getMethod().getName();
        RateLimitResult result;
        try{
            result = limiter.check(id,rule.limit(),rule.windowSeconds());
        }catch(DataAccessException e){
            log.warn("Redis unavailable, allowing request to {}: {}",
                    req.getRequestURI(), e.getMessage());
            return true;
        }
        res.setHeader("X-RateLimit-Limit", String.valueOf(rule.limit()));
        res.setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));
        metrics.counter("ratelimit.requests",
                        "outcome", result.allowed() ? "allowed" : "blocked")
                .increment();
        if (result.allowed()) return true;

        res.setStatus(429);
        res.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
        res.setContentType("application/json");
        res.getWriter().write("""
        {"error":"Too Many Requests","retryAfterSeconds":%d}"""
                .formatted(result.retryAfterSeconds()));
        return false;
    }
}