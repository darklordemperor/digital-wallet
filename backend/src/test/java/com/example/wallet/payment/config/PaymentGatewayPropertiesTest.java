package com.example.wallet.payment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PaymentGatewayPropertiesTest {

    @Test
    void rejectsBlankOrShortWebhookSecret() {
        assertThatThrownBy(() -> new PaymentGatewayProperties(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PAYMENT_WEBHOOK_SECRET");
        assertThatThrownBy(() -> new PaymentGatewayProperties("too-short-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void acceptsValidSecret() {
        PaymentGatewayProperties props = new PaymentGatewayProperties("valid-webhook-secret-key-at-least-32-bytes");
        assertThat(props.webhookSecret()).hasSizeGreaterThanOrEqualTo(32);
    }
}
