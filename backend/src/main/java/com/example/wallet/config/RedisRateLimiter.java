package com.example.wallet.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Token bucket in Redis, shared by every backend instance. One Lua script reads, refills, takes a token and writes
 * back atomically, using the Redis server clock so instances with skewed clocks agree. Redis holds no business data
 * here, only buckets that expire after 2 idle minutes (an expired bucket is simply a full one).
 *
 * <p><b>Degraded mode.</b> An outage of the limiter must not take login and payments down, but it must not turn
 * limiting off either. A failed Redis call is answered by a per-instance in-memory bucket instead. After
 * {@code failure-threshold} consecutive failures the circuit opens: Redis is not called at all for
 * {@code open-duration} (so a slow Redis stops adding its 500 ms timeout to every request), then one probe call
 * decides whether to close the circuit again.
 */
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "redis")
public class RedisRateLimiter implements RateLimiter {

    static final String KEY_PREFIX = "ratelimit:";

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    /** KEYS[1] bucket; ARGV[1] capacity per minute. Returns 0 (allowed) or seconds to wait. */
    private static final RedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local capacity = tonumber(ARGV[1])
            local t = redis.call('TIME')
            local now = tonumber(t[1]) * 1000000 + tonumber(t[2])
            local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
            local tokens = tonumber(data[1])
            local ts = tonumber(data[2])
            if tokens == nil or ts == nil then
              tokens = capacity
              ts = now
            end
            tokens = math.min(capacity, tokens + (now - ts) * capacity / 60000000)
            local retry = 0
            if tokens >= 1 then
              tokens = tokens - 1
            else
              retry = math.max(1, math.ceil((1 - tokens) * 60 / capacity))
            end
            redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
            redis.call('PEXPIRE', KEYS[1], 120000)
            return retry
            """, Long.class);

    /** Values of the {@code wallet.ratelimit.circuit.state} gauge. */
    enum CircuitState {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    private final StringRedisTemplate redis;
    private final int failureThreshold;
    private final long openNanos;
    private final LongSupplier nanoTime;
    private final Counter errors;
    private final Counter fallbackDecisions;

    private final Object lock = new Object();
    private CircuitState state = CircuitState.CLOSED;
    private int consecutiveFailures;
    private long openedAtNanos;
    private TokenBucketRateLimiter fallback;

    @Autowired
    public RedisRateLimiter(
            StringRedisTemplate redis,
            MeterRegistry meterRegistry,
            @Value("${wallet.rate-limit.redis.failure-threshold:3}") int failureThreshold,
            @Value("${wallet.rate-limit.redis.open-duration:PT30S}") Duration openDuration) {
        this(redis, meterRegistry, failureThreshold, openDuration, System::nanoTime);
    }

    RedisRateLimiter(
            StringRedisTemplate redis,
            MeterRegistry meterRegistry,
            int failureThreshold,
            Duration openDuration,
            LongSupplier nanoTime) {
        if (failureThreshold < 1 || openDuration.isNegative() || openDuration.isZero()) {
            throw new IllegalStateException(
                    "wallet.rate-limit.redis.failure-threshold must be >= 1 and open-duration positive");
        }
        this.redis = redis;
        this.failureThreshold = failureThreshold;
        this.openNanos = openDuration.toNanos();
        this.nanoTime = nanoTime;
        this.fallback = new TokenBucketRateLimiter(nanoTime);
        this.errors = Counter.builder("wallet.ratelimit.store.errors")
                .description("Rate-limit Redis calls that failed (answered by the in-memory fallback)")
                .register(meterRegistry);
        this.fallbackDecisions = Counter.builder("wallet.ratelimit.fallback.decisions")
                .description("Rate-limit decisions made by the per-instance in-memory fallback")
                .register(meterRegistry);
        Gauge.builder(
                        "wallet.ratelimit.circuit.state",
                        this,
                        limiter -> limiter.state().ordinal())
                .description("Redis rate-limit circuit: 0 closed, 1 open (in-memory fallback), 2 half-open")
                .register(meterRegistry);
    }

    @Override
    public long tryConsume(String key, int perMinute) {
        if (!shouldCallRedis()) {
            return useFallback(key, perMinute);
        }
        try {
            Long retryAfter = redis.execute(SCRIPT, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
            onSuccess();
            return retryAfter == null ? 0 : retryAfter;
        } catch (DataAccessException ex) {
            errors.increment();
            onFailure(ex);
            return useFallback(key, perMinute);
        }
    }

    CircuitState state() {
        synchronized (lock) {
            return state;
        }
    }

    private boolean shouldCallRedis() {
        synchronized (lock) {
            if (state == CircuitState.CLOSED) {
                return true;
            }
            if (state == CircuitState.OPEN && nanoTime.getAsLong() - openedAtNanos >= openNanos) {
                // Let exactly one caller probe Redis; everyone else stays on the fallback meanwhile.
                state = CircuitState.HALF_OPEN;
                return true;
            }
            return false;
        }
    }

    private void onSuccess() {
        synchronized (lock) {
            if (state != CircuitState.CLOSED) {
                log.info("Rate-limit store reachable again; circuit closed");
                // Fresh fallback next time: stale local buckets must not outlive the outage.
                fallback = new TokenBucketRateLimiter(nanoTime);
            }
            state = CircuitState.CLOSED;
            consecutiveFailures = 0;
        }
    }

    private void onFailure(DataAccessException ex) {
        synchronized (lock) {
            consecutiveFailures++;
            if (state == CircuitState.HALF_OPEN || consecutiveFailures >= failureThreshold) {
                if (state != CircuitState.OPEN) {
                    log.warn(
                            "Rate-limit store unavailable ({}); circuit open, using in-memory buckets for {} s",
                            ex.getClass().getSimpleName(),
                            Duration.ofNanos(openNanos).toSeconds());
                }
                state = CircuitState.OPEN;
                openedAtNanos = nanoTime.getAsLong();
            } else {
                log.warn(
                        "Rate-limit store call failed ({}); using in-memory bucket",
                        ex.getClass().getSimpleName());
            }
        }
    }

    private long useFallback(String key, int perMinute) {
        fallbackDecisions.increment();
        TokenBucketRateLimiter current;
        synchronized (lock) {
            current = fallback;
        }
        return current.tryConsume(key, perMinute);
    }
}
