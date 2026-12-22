package com.example.wallet.config;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * In-memory token bucket per key. Each bucket holds {@code perMinute} tokens and refills continuously at
 * {@code perMinute / 60} tokens per second. Single-instance only: with several app instances set
 * {@code wallet.rate-limit.store=redis} ({@link RedisRateLimiter}).
 */
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "memory", matchIfMissing = true)
public class TokenBucketRateLimiter implements RateLimiter {

    private static final long NANOS_PER_MINUTE = TimeUnit.MINUTES.toNanos(1);
    private static final long IDLE_EVICTION_NANOS = TimeUnit.MINUTES.toNanos(2);

    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final LongSupplier nanoTime;

    @Autowired
    public TokenBucketRateLimiter() {
        this(System::nanoTime);
    }

    TokenBucketRateLimiter(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /**
     * Takes one token for {@code key}.
     *
     * @return 0 when allowed, otherwise the whole seconds to wait before a token is available (at least 1)
     */
    @Override
    public long tryConsume(String key, int perMinute) {
        long now = nanoTime.getAsLong();
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(perMinute, now));
        return bucket.tryConsume(perMinute, now);
    }

    @Scheduled(fixedDelay = 60_000)
    public void evictIdle() {
        long now = nanoTime.getAsLong();
        buckets.entrySet().removeIf(entry -> now - entry.getValue().lastSeenNanos() > IDLE_EVICTION_NANOS);
    }

    int size() {
        return buckets.size();
    }

    private static final class Bucket {
        private double tokens;
        private long lastRefillNanos;

        Bucket(int capacity, long now) {
            this.tokens = capacity;
            this.lastRefillNanos = now;
        }

        synchronized long tryConsume(int capacity, long now) {
            double refill = (double) (now - lastRefillNanos) * capacity / NANOS_PER_MINUTE;
            tokens = Math.min(capacity, tokens + refill);
            lastRefillNanos = now;
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return 0;
            }
            double secondsUntilToken = (1.0 - tokens) * 60.0 / capacity;
            return Math.max(1, (long) Math.ceil(secondsUntilToken));
        }

        synchronized long lastSeenNanos() {
            return lastRefillNanos;
        }
    }
}
