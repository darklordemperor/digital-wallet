package com.example.wallet.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Per-minute request budgets. Auth limits are keyed by client IP, money-moving limits by user id. */
@ConfigurationProperties(prefix = "wallet.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10") int authPerMinute,
        @DefaultValue("30") int refreshPerMinute,
        @DefaultValue("30") int transferPerMinute,
        @DefaultValue("30") int topupPerMinute) {

    public RateLimitProperties {
        if (authPerMinute < 1 || refreshPerMinute < 1 || transferPerMinute < 1 || topupPerMinute < 1) {
            throw new IllegalStateException("wallet.rate-limit.* budgets must be at least 1 per minute");
        }
    }
}
