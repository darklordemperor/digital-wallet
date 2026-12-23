package com.example.notification.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Token bucket per key: a full minute's budget at once, refilled evenly. With Redis on, all instances share one bucket
 * per key. Without Redis, or for 30 seconds after it failed, each instance counts for itself.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    static final String KEY_PREFIX = "notification:ratelimit:";
    private static final long NANOS_PER_MINUTE = Duration.ofMinutes(1).toNanos();
    private static final long REDIS_PAUSE_NANOS = Duration.ofSeconds(30).toNanos();

    /** Reads, refills and takes in one step, with the clock of Redis. An expired bucket is a full one. */
    private static final RedisScript<Long> TAKE = new DefaultRedisScript<>("""
            local capacity = tonumber(ARGV[1])
            local t = redis.call('TIME')
            local now = tonumber(t[1]) * 1000000 + tonumber(t[2])
            local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
            local tokens = tonumber(data[1]) or capacity
            tokens = math.min(capacity, tokens + (now - (tonumber(data[2]) or now)) * capacity / 60000000)
            local wait = 0
            if tokens >= 1 then
              tokens = tokens - 1
            else
              wait = math.max(1, math.ceil((1 - tokens) * 60 / capacity))
            end
            redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
            redis.call('PEXPIRE', KEYS[1], 60000)
            return wait
            """, Long.class);

    private final StringRedisTemplate redis;
    private final boolean redisEnabled;
    private final Counter redisErrors;
    private final LongSupplier nanoTime;
    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private volatile Long redisFailedAt;

    @Autowired
    public RateLimiter(
            StringRedisTemplate redis,
            @Value("${notification.redis.enabled:false}") boolean redisEnabled,
            MeterRegistry meterRegistry) {
        this(redis, redisEnabled, meterRegistry, System::nanoTime);
    }

    RateLimiter(StringRedisTemplate redis, boolean redisEnabled, MeterRegistry meterRegistry, LongSupplier nanoTime) {
        this.redis = redis;
        this.redisEnabled = redisEnabled;
        this.redisErrors = meterRegistry.counter("wallet.ratelimit.store.errors");
        this.nanoTime = nanoTime;
    }

    /** Takes one token. Returns 0 when allowed, otherwise the seconds until the next token. */
    public long tryConsume(String key, int perMinute) {
        Long failedAt = redisFailedAt;
        if (redisEnabled && (failedAt == null || nanoTime.getAsLong() - failedAt >= REDIS_PAUSE_NANOS)) {
            try {
                Long wait = redis.execute(TAKE, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
                redisFailedAt = null;
                return wait == null ? 0 : wait;
            } catch (DataAccessException ex) {
                redisFailedAt = nanoTime.getAsLong();
                redisErrors.increment();
                log.warn(
                        "Redis failed ({}): this instance counts requests by itself for 30 s",
                        ex.getClass().getSimpleName());
            }
        }
        long now = nanoTime.getAsLong();
        return buckets.computeIfAbsent(key, k -> new Bucket(perMinute, now)).take(perMinute, now);
    }

    @Scheduled(fixedDelay = 60_000)
    void removeFullBuckets() {
        long now = nanoTime.getAsLong();
        buckets.values().removeIf(bucket -> bucket.idleSince(now) > NANOS_PER_MINUTE);
    }

    private static final class Bucket {
        private double tokens;
        private long updatedAt;

        Bucket(int capacity, long now) {
            this.tokens = capacity;
            this.updatedAt = now;
        }

        synchronized long take(int capacity, long now) {
            tokens = Math.min(capacity, tokens + (double) (now - updatedAt) * capacity / NANOS_PER_MINUTE);
            updatedAt = now;
            if (tokens >= 1) {
                tokens -= 1;
                return 0;
            }
            return Math.max(1, (long) Math.ceil((1 - tokens) * 60 / capacity));
        }

        synchronized long idleSince(long now) {
            return now - updatedAt;
        }
    }
}
