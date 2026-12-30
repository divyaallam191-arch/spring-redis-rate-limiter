package com.ratelimiter.apiratelimiter.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.Map;

@ConfigurationProperties("ratelimit")
public record ApiKeyProperties(Map<String, String> clients) {
    public String findClient(String key) {
        if (clients == null || key == null || key.isBlank()) return null;
        return clients.entrySet().stream()
                .filter(e -> e.getValue().equals(key))
                .map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }
}