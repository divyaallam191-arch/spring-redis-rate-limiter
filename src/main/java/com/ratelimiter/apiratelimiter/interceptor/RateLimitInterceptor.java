package com.ratelimiter.apiratelimiter.interceptor;

import com.ratelimiter.apiratelimiter.annotation.RateLimit;
import com.ratelimiter.apiratelimiter.limiter.RateLimitResult;
import com.ratelimiter.apiratelimiter.limiter.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Objects;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
    private final RateLimiter limiter;

    public RateLimitInterceptor(RateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (!(handler instanceof HandlerMethod method)) return true;

        RateLimit rule = method.getMethodAnnotation(RateLimit.class);
        if (rule == null) return true;

        String user = Objects.requireNonNullElse(req.getHeader("X-User-Id"), req.getRemoteAddr());
        String id = user + ":" + method.getBeanType().getSimpleName()
                + "." + method.getMethod().getName();
        RateLimitResult result;
        try{
            result = limiter.check(id,rule.limit(),rule.windowSeconds());
        }catch(DataAccessException e){
            System.err.println("Redis unavailable, allowing request: "+e.getMessage());
            return true;
        }


        if (!result.allowed()) {
            res.setStatus(429);
            res.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
        }
        return result.allowed();
    }
}