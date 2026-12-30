package com.ratelimiter.apiratelimiter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "ratelimit.algorithm=fixed",
        "ratelimit.clients.dave=test-dave"
})
@AutoConfigureMockMvc
@Testcontainers
class FixedWindowRateLimitTest {

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis =
            new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    MockMvc mvc;

    @Autowired
    StringRedisTemplate template;

    @Test
    void blocksSixthRequestAndSetsExpiry() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/orders").header("X-API-Key", "test-dave"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/orders").header("X-API-Key", "test-dave"))
                .andExpect(status().isTooManyRequests());

        long ttl = template.getExpire("rate:dave:OrderController.orders");
        assertTrue(ttl > 0 && ttl <= 60);
    }
}

