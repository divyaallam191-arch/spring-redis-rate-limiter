package com.ratelimiter.apiratelimiter.controller;

import com.ratelimiter.apiratelimiter.annotation.RateLimit;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {
    @GetMapping("/api/orders")
    @RateLimit(limit=5,windowSeconds =60)
    public String orders() {
        return "Here are your orders";
    }

    @RateLimit(limit=2,windowSeconds = 60)
    @GetMapping("/api/reports")
    public String reports(){
        return "Here is your report";
    }
}
