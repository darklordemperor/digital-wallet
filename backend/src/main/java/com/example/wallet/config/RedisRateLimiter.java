package com.example.wallet.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * Token bucket in Redis, shared by every backend instance. One Lua script reads, refills, takes a token and writes
 * back atomically, using the Redis server clock so instances with skewed clocks agree.
 *
 * <p>If Redis is unreachable the request is allowed (fail open) and {@code wallet.ratelimit.store.errors} is
 * incremented: an outage of the limiter must not take login and payments down with it.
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

    private final StringRedisTemplate redis;
    private final Counter errors;

    public RedisRateLimiter(StringRedisTemplate redis, MeterRegistry meterRegistry) {
        this.redis = redis;
        this.errors = Counter.builder("wallet.ratelimit.store.errors")
                .description("Rate-limit checks skipped because Redis was unavailable (requests allowed)")
                .register(meterRegistry);
    }

    @Override
    public long tryConsume(String key, int perMinute) {
        try {
            Long retryAfter = redis.execute(SCRIPT, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
            return retryAfter == null ? 0 : retryAfter;
        } catch (DataAccessException ex) {
            errors.increment();
            log.warn(
                    "Rate-limit store unavailable, allowing request: {}",
                    ex.getClass().getSimpleName());
            return 0;
        }
    }
}
