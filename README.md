# Spring Redis Rate Limiter

An API rate limiter built with **Spring Boot and Redis**, supporting per-client, per-endpoint limits with Token Bucket and Fixed Window algorithms.

## Features

- **Two algorithms:** Token Bucket and Fixed Window, selected in application properties.
- **Atomic Redis operations:** Lua scripts keep concurrent requests from bypassing limits.
- **Per-client identification:** API keys sent in the `X-API-Key` header.
- **Per-endpoint limits:** configured with the `@RateLimit` annotation.
- **Clear responses:** `429 Too Many Requests` with a JSON body and `Retry-After`.
- **Rate-limit headers:** `X-RateLimit-Limit` and `X-RateLimit-Remaining`.
- **Monitoring:** allowed and blocked counts through Actuator and Micrometer.
- **Integration tests:** JUnit, MockMvc and Testcontainers.

## Tech Stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2.1 |
| Rate-limit store | Redis 7 |
| Atomic operations | Redis Lua scripts |
| Monitoring | Spring Boot Actuator, Micrometer |
| Testing | JUnit, MockMvc, Testcontainers |
| Load testing | k6 |
| Build | Maven |
| Containers | Docker, Docker Compose |

## Architecture

```text
                   Incoming Request
                          |
                          v
                 RateLimitInterceptor ---- missing/unknown key ----> HTTP 401
                          |
                          v
                    RateLimiter
                          |
                          v
                   Redis (Lua script)
                          |
                 +--------+--------+
                 |                 |
              Allowed           Blocked
                 |                 |
                 v                 v
             Controller         HTTP 429
                 |
                 v
             HTTP 200
```

## Usage

```java
@RateLimit(limit = 5, windowSeconds = 60)
@GetMapping("/api/orders")
public String orders() {
    return "Here are your orders";
}
```

With Token Bucket, a client can burst 5 requests, then gets one more every 12 seconds. With Fixed Window, a client gets 5 requests per 60-second window.

## Rate-Limiting Algorithms

| Algorithm | Behaviour | Trade-off |
|---|---|---|
| Token Bucket | Allows bursts up to capacity and refills continuously | Tracks tokens and timestamps |
| Fixed Window | Counts requests within a time window | Can allow nearly twice the limit around window boundaries |

Choose one in `application.properties`:

```properties
ratelimit.algorithm=token   # or: fixed
```

This project is set to `token`. If the property is missing, Fixed Window is used.

## Quick Start

### Prerequisites

- Docker and Docker Compose
- Git
- Java 21 (to run the tests)

### 1. Clone the repository

```bash
git clone https://github.com/divyaallam191-arch/spring-redis-rate-limiter.git
cd spring-redis-rate-limiter
```

### 2. Start the application

```bash
ALICE_API_KEY=my-local-key docker compose up --build
```

### 3. Send a request

```bash
curl -i -H "X-API-Key: my-local-key" http://localhost:8080/api/orders
```

Repeat it until you receive `429 Too Many Requests`.

## Response Behaviour

| Scenario | Result |
|---|---|
| Valid key, within limit | 200 OK |
| Rate limit exceeded | 429 Too Many Requests |
| Missing or unknown key | 401 Unauthorized |
| Redis unavailable | Request allowed (fail open) |

`X-RateLimit-Limit` and `X-RateLimit-Remaining` are sent with rate-limit decisions. `Retry-After` is sent only with `429`.

## Design Decisions

### Atomic Redis operations

A limit check reads state, decides and updates. Done as separate commands, simultaneous requests can race. A Lua script runs these steps as one atomic operation.

### Fail open

If Redis is unavailable, requests continue and a warning is logged. This favours availability over strict limits. Where abuse is costly, failing closed is better.

## Testing

```bash
./mvnw test
```

Testcontainers runs Redis in Docker, so **Docker must be running**.

## Load Testing

k6, 50 virtual users for 30 seconds, one endpoint, one API key, Token Bucket.

| Metric | Result |
|---|---:|
| Total requests | 75,680 |
| Throughput | ~2,522 requests/sec |
| Median latency | 15.78 ms |
| p95 latency | 37.13 ms |
| Maximum latency | 1.2 sec |
| Unexpected responses | 0 |

A separate run showed 7 allowed requests, as expected: a burst of 5 plus 2 refilled in 30 seconds.

**Test environment:** application, Redis and k6 on the same machine.

- CPU: AMD Ryzen 5 7535U (6 cores, 12 logical processors)
- RAM: 8 GB

Nearly all requests were rejected with `429`, so these results mainly reflect the rejection path. Latency is end to end, not Redis execution time.

### Run the load test

```bash
ALICE_API_KEY=my-local-key docker compose up --build -d
docker run --rm -i grafana/k6 run - < load-test.js
docker compose down
```

## Project Structure

```text
.
├── src/
│   ├── main/
│   │   ├── java/com/ratelimiter/demo/
│   │   │   ├── annotation/    # @RateLimit
│   │   │   ├── config/        # Web and API key configuration
│   │   │   ├── controller/    # Sample endpoints
│   │   │   ├── limiter/       # Rate-limiting algorithms
│   │   │   ├── web/           # Rate-limit interceptor
│   │   │   └── DemoApplication.java
│   │   └── resources/
│   │       ├── scripts/       # Redis Lua scripts
│   │       └── application.properties
│   └── test/java/             # Integration tests
├── Dockerfile
├── docker-compose.yml
├── load-test.js
└── pom.xml
```

## Limitations

- API keys come from configuration and are not hashed or stored in a database.
- Actuator endpoints have no authentication.
- Limits are not enforced while Redis is unavailable.

## Future Improvements

- Persistent API keys with secure storage.
- Access control for Actuator endpoints.
- Configurable fail-open or fail-closed policy.
- Load tests covering successful as well as rejected requests.
