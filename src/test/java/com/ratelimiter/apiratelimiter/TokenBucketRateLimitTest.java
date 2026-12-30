package com.ratelimiter.apiratelimiter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Collections;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "ratelimit.algorithm=token",
        "ratelimit.clients.alice=test-alice",
        "ratelimit.clients.bob=test-bob",
        "ratelimit.clients.carol=test-carol"
})
@AutoConfigureMockMvc
@Testcontainers
class TokenBucketRateLimitTest {

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis =
            new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    MockMvc mvc;

    @Test
    void blocksSixthRequestButNotOtherUsers() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/orders").header("X-API-Key", "test-alice"))
                    .andExpect(status().isOk());
        }

        mvc.perform(get("/api/orders").header("X-API-Key", "test-alice"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        mvc.perform(get("/api/orders").header("X-API-Key", "test-bob"))
                .andExpect(status().isOk());
    }
    @Test
    void allowsOnlyFiveSimultaneousRequests() throws Exception {
        Callable<Integer> request = () -> mvc
                .perform(get("/api/orders").header("X-API-Key", "test-carol"))
                .andReturn().getResponse().getStatus();

        int allowed = 0;
        try (var pool = Executors.newFixedThreadPool(20)) {
            for (var result : pool.invokeAll(Collections.nCopies(20, request))) {
                if (result.get() == 200) allowed++;
            }
        }

        assertEquals(5, allowed);
    }
}