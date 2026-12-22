package com.example.wallet.config;

import com.example.wallet.reporting.application.usecase.MonthlySummaryCache;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/**
 * Report cache. {@code wallet.cache.store=redis} shares entries between backend instances (keys
 * {@code wallet:cache:monthlySummary::<walletId>:<yyyy-MM>}, separate from the rate limiter's keys);
 * {@code memory} (default, no Redis needed) keeps them per instance.
 *
 * <p>A Redis error never fails the request: {@link #errorHandler()} logs it, counts
 * {@code wallet.cache.errors}, and Spring then reads from the database. That fallback is only for this
 * report cache; the rate limiter keeps its own circuit breaker and policy.
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    private final Counter errors;

    public CacheConfig(MeterRegistry registry) {
        this.errors = Counter.builder("wallet.cache.errors")
                .description("Cache store errors; the request fell back to the database")
                .register(registry);
    }

    @Bean
    @ConditionalOnProperty(name = "wallet.cache.store", havingValue = "redis")
    CacheManager redisCacheManager(
            RedisConnectionFactory connectionFactory, @Value("${wallet.cache.ttl:PT6H}") Duration ttl) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("wallet:cache:")
                .entryTtl(ttl)
                .disableCachingNullValues();
        // Lettuce writes in the background by default: a read right after a refresh could still see the old entry,
        // and a failed write would never reach errorHandler().
        RedisCacheWriter writer = RedisCacheWriter.create(
                connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
        return RedisCacheManager.builder(writer)
                .cacheDefaults(defaults)
                .initialCacheNames(Set.of(MonthlySummaryCache.CACHE))
                .enableStatistics()
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "wallet.cache.store", havingValue = "memory", matchIfMissing = true)
    CacheManager memoryCacheManager() {
        return new ConcurrentMapCacheManager(MonthlySummaryCache.CACHE);
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
                record("get", cache, ex);
            }

            @Override
            public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
                record("put", cache, ex);
            }

            @Override
            public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
                record("evict", cache, ex);
            }

            @Override
            public void handleCacheClearError(RuntimeException ex, Cache cache) {
                record("clear", cache, ex);
            }
        };
    }

    private void record(String operation, Cache cache, RuntimeException ex) {
        errors.increment();
        // No key in the log: it contains the wallet id.
        log.warn("Cache {} on {} failed, using the database instead: {}", operation, cache.getName(), ex.toString());
    }
}
