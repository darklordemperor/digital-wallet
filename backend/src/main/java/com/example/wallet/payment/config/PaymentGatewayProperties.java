package com.example.wallet.payment.config;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wallet.payment-gateway")
public record PaymentGatewayProperties(String webhookSecret) {

    static final int MIN_SECRET_BYTES = 32;

    public PaymentGatewayProperties {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException("wallet.payment-gateway.webhook-secret is not set;"
                    + " provide the PAYMENT_WEBHOOK_SECRET environment variable");
        }
        if (webhookSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "wallet.payment-gateway.webhook-secret must be at least " + MIN_SECRET_BYTES + " bytes");
        }
    }
}
