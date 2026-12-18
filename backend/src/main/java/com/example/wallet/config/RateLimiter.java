package com.example.wallet.config;

/** Token-bucket rate limiter. Implementations: in-memory (one instance) or Redis (shared by all instances). */
public interface RateLimiter {

    /**
     * Takes one token for {@code key}.
     *
     * @return 0 when allowed, otherwise the whole seconds to wait before a token is available (at least 1)
     */
    long tryConsume(String key, int perMinute);
}
