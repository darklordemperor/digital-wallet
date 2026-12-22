package com.example.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Budgets per user and minute. A page that waits for an emailed code asks twice a second for up to 20 seconds. */
@ConfigurationProperties(prefix = "notification.rate-limit")
record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("240") int requestsPerMinute,
        @DefaultValue("30") int streamPerMinute) {

    RateLimitProperties {
        if (requestsPerMinute < 1 || streamPerMinute < 1) {
            throw new IllegalStateException("notification.rate-limit.* budgets must be at least 1 per minute");
        }
    }
}
