package com.example.wallet.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;

import com.example.wallet.config.RedisRateLimiter.CircuitState;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

/** Circuit breaker state machine, with a fake clock and a mocked Redis template. */
class RedisRateLimiterCircuitTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final AtomicLong clock = new AtomicLong();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final RedisRateLimiter limiter =
            new RedisRateLimiter(redis, registry, 3, Duration.ofSeconds(30), clock::get);

    @SuppressWarnings("unchecked")
    private void redisDown() {
        given(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .willThrow(new RedisConnectionFailureException("down"));
    }

    @SuppressWarnings("unchecked")
    private void redisUp() {
        reset(redis);
        given(redis.execute(any(RedisScript.class), anyList(), anyString())).willReturn(0L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void opensAfterConsecutiveFailuresAndStopsCallingRedis() {
        redisDown();

        for (int i = 0; i < 3; i++) {
            limiter.tryConsume("user:" + i, 30);
        }
        assertThat(limiter.state()).isEqualTo(CircuitState.OPEN);
        assertThat(gauge()).isEqualTo(1.0);

        limiter.tryConsume("user:x", 30);
        limiter.tryConsume("user:y", 30);
        // No 500 ms Redis timeout per request while open.
        then(redis).should(times(3)).execute(any(RedisScript.class), anyList(), anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void probesAfterOpenDurationAndClosesWhenRedisIsBack() {
        redisDown();
        for (int i = 0; i < 3; i++) {
            limiter.tryConsume("k", 30);
        }
        redisUp();

        clock.addAndGet(Duration.ofSeconds(29).toNanos());
        limiter.tryConsume("k", 30);
        then(redis).should(never()).execute(any(RedisScript.class), anyList(), anyString());

        clock.addAndGet(Duration.ofSeconds(1).toNanos());
        assertThat(limiter.tryConsume("k", 30)).isZero();
        assertThat(limiter.state()).isEqualTo(CircuitState.CLOSED);
        assertThat(gauge()).isEqualTo(0.0);
    }

    @Test
    void failedProbeReopensTheCircuit() {
        redisDown();
        for (int i = 0; i < 3; i++) {
            limiter.tryConsume("k", 30);
        }
        clock.addAndGet(Duration.ofSeconds(31).toNanos());

        limiter.tryConsume("k", 30);

        assertThat(limiter.state()).isEqualTo(CircuitState.OPEN);
    }

    @Test
    void fallbackStillLimitsWhileOpen() {
        redisDown();
        for (int i = 0; i < 3; i++) {
            limiter.tryConsume("warmup:" + i, 30);
        }

        assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
        assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
        assertThat(limiter.tryConsume("login:ip:1", 2)).isPositive();
    }

    @Test
    void singleFailureDoesNotOpen() {
        redisDown();
        limiter.tryConsume("k", 30);
        redisUp();
        limiter.tryConsume("k", 30);

        assertThat(limiter.state()).isEqualTo(CircuitState.CLOSED);
    }

    @Test
    void invalidConfigurationFailsFast() {
        assertThatThrownBy(() -> new RedisRateLimiter(redis, registry, 0, Duration.ofSeconds(30), clock::get))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new RedisRateLimiter(redis, registry, 3, Duration.ZERO, clock::get))
                .isInstanceOf(IllegalStateException.class);
    }

    private double gauge() {
        return registry.get("wallet.ratelimit.circuit.state").gauge().value();
    }
}
