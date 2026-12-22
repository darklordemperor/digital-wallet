package com.example.wallet.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/** Runs the real Lua script against a Redis container; no Spring context needed. */
@Testcontainers
class RedisRateLimiterTest {

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate template;

    @BeforeAll
    static void connect() {
        connectionFactory = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379)));
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        template = new StringRedisTemplate(connectionFactory);
        template.afterPropertiesSet();
    }

    @AfterAll
    static void disconnect() {
        connectionFactory.destroy();
    }

    @Test
    void shouldAllowTheBudgetThenAskToWait() {
        RedisRateLimiter limiter = limiter(template, new SimpleMeterRegistry());
        String key = "auth:ip:" + UUID.randomUUID();

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryConsume(key, 3)).isZero();
        }
        // 3 per minute: the next token is about 20 seconds away.
        assertThat(limiter.tryConsume(key, 3)).isBetween(1L, 20L);
        assertThat(template.getExpire(RedisRateLimiter.KEY_PREFIX + key)).isPositive();
    }

    @Test
    void bucketsShouldBeIndependentPerKey() {
        RedisRateLimiter limiter = limiter(template, new SimpleMeterRegistry());
        String a = "a:" + UUID.randomUUID();
        String b = "b:" + UUID.randomUUID();

        assertThat(limiter.tryConsume(a, 1)).isZero();
        assertThat(limiter.tryConsume(a, 1)).isPositive();
        assertThat(limiter.tryConsume(b, 1)).isZero();
    }

    @Test
    void concurrentCallersFromSeveralInstancesShouldShareOneBudget() throws Exception {
        // Two limiter objects stand in for two backend instances using the same Redis.
        RedisRateLimiter first = limiter(template, new SimpleMeterRegistry());
        RedisRateLimiter second = limiter(template, new SimpleMeterRegistry());
        String key = "transfer:user:" + UUID.randomUUID();
        List<Callable<Long>> calls = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            RedisRateLimiter limiter = i % 2 == 0 ? first : second;
            calls.add(() -> limiter.tryConsume(key, 10));
        }

        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            long allowed = 0;
            for (Future<Long> result : pool.invokeAll(calls)) {
                if (result.get() == 0) {
                    allowed++;
                }
            }
            // Exactly the budget passes (the refill during this short test is well under one token).
            assertThat(allowed).isEqualTo(10);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void unreachableRedisShouldDegradeToInMemoryBucketsNotFailFullyOpen() {
        LettuceConnectionFactory dead = new LettuceConnectionFactory(new RedisStandaloneConfiguration("localhost", 1));
        dead.afterPropertiesSet();
        dead.start();
        try {
            StringRedisTemplate deadTemplate = new StringRedisTemplate(dead);
            deadTemplate.afterPropertiesSet();
            SimpleMeterRegistry registry = new SimpleMeterRegistry();
            RedisRateLimiter limiter = limiter(deadTemplate, registry);

            // The local bucket still enforces the budget while Redis is down.
            assertThat(limiter.tryConsume("k", 1)).isZero();
            assertThat(limiter.tryConsume("k", 1)).isPositive();
            assertThat(registry.counter("wallet.ratelimit.store.errors").count())
                    .isEqualTo(2.0);
            assertThat(registry.counter("wallet.ratelimit.fallback.decisions").count())
                    .isEqualTo(2.0);
        } finally {
            dead.destroy();
        }
    }

    private static RedisRateLimiter limiter(StringRedisTemplate redis, SimpleMeterRegistry registry) {
        return new RedisRateLimiter(redis, registry, 3, Duration.ofSeconds(30), System::nanoTime);
    }
}
