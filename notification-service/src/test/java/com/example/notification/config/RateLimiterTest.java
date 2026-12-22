package com.example.notification.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class RateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);

    @Test
    void withoutRedisShouldAllowTheBudgetAndThenRefillEvenly() {
        RateLimiter limiter = new RateLimiter(redis, false, new SimpleMeterRegistry(), now::get);
        assertThat(limiter.tryConsume("a", 2)).isZero();
        assertThat(limiter.tryConsume("a", 2)).isZero();
        assertThat(limiter.tryConsume("a", 2)).isEqualTo(30);
        assertThat(limiter.tryConsume("b", 2)).isZero();

        now.addAndGet(Duration.ofSeconds(30).toNanos());
        limiter.removeFullBuckets();
        assertThat(limiter.tryConsume("a", 2)).isZero();
        assertThat(limiter.tryConsume("a", 2)).isEqualTo(30);
    }

    @Test
    void redisOutageShouldStillLimitAndNotSlowDownEveryRequest() {
        when(redis.execute(any(RedisScript.class), anyList(), any()))
                .thenThrow(new RedisConnectionFailureException("x"));
        RateLimiter limiter = new RateLimiter(redis, true, new SimpleMeterRegistry(), now::get);
        assertThat(limiter.tryConsume("a", 1)).isZero();
        assertThat(limiter.tryConsume("a", 1)).isEqualTo(60);
        verify(redis, times(1)).execute(any(RedisScript.class), anyList(), any());

        now.addAndGet(Duration.ofSeconds(30).toNanos());
        limiter.tryConsume("a", 1);
        verify(redis, times(2)).execute(any(RedisScript.class), anyList(), any());
    }
}
