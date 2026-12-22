package com.example.wallet.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TokenBucketRateLimiterTest {

    private final AtomicLong clock = new AtomicLong(0);
    private final TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(clock::get);

    @Test
    void shouldAllowBurstUpToCapacityThenReject() {
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryConsume("k", 3)).isZero();
        }
        // 3 per minute -> one token every 20 seconds.
        assertThat(limiter.tryConsume("k", 3)).isEqualTo(20);
    }

    @Test
    void shouldRefillOverTime() {
        for (int i = 0; i < 3; i++) {
            limiter.tryConsume("k", 3);
        }
        advanceSeconds(10);
        assertThat(limiter.tryConsume("k", 3)).isEqualTo(10);
        advanceSeconds(10);
        assertThat(limiter.tryConsume("k", 3)).isZero();
    }

    @Test
    void shouldNeverRefillAboveCapacity() {
        limiter.tryConsume("k", 2);
        advanceSeconds(600);
        assertThat(limiter.tryConsume("k", 2)).isZero();
        assertThat(limiter.tryConsume("k", 2)).isZero();
        assertThat(limiter.tryConsume("k", 2)).isPositive();
    }

    @Test
    void shouldKeepKeysIndependent() {
        limiter.tryConsume("a", 1);
        assertThat(limiter.tryConsume("a", 1)).isPositive();
        assertThat(limiter.tryConsume("b", 1)).isZero();
    }

    @Test
    void shouldEvictIdleBuckets() {
        limiter.tryConsume("idle", 5);
        advanceSeconds(30);
        limiter.tryConsume("active", 5);
        advanceSeconds(100);

        limiter.evictIdle();

        assertThat(limiter.size()).isEqualTo(1);
    }

    private void advanceSeconds(long seconds) {
        clock.addAndGet(TimeUnit.SECONDS.toNanos(seconds));
    }
}
