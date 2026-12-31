package com.example.wallet.payment.application.usecase;

import com.example.wallet.payment.domain.model.WebhookSignature;
import com.example.wallet.shared.application.usecase.JsonText;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Stands in for the payment provider: signs its events and delivers them to the webhook handler. */
@Service
class MockPaymentGateway {

    private final SettleCardTopupUseCase settleCardTopup;
    private final Clock clock;
    private final String webhookSecret;

    MockPaymentGateway(
            SettleCardTopupUseCase settleCardTopup,
            Clock clock,
            @Value("${wallet.payment-gateway.webhook-secret}") String webhookSecret) {
        this.settleCardTopup = settleCardTopup;
        this.clock = clock;
        this.webhookSecret = webhookSecret;
    }

    IntentView reportPaid(UUID intentId, String requestId) {
        return deliver(new WebhookEvent(newEventId(), WebhookEvent.SUCCEEDED, intentId, null), requestId);
    }

    IntentView reportDeclined(UUID intentId, String reason, String requestId) {
        return deliver(new WebhookEvent(newEventId(), WebhookEvent.FAILED, intentId, reason), requestId);
    }

    /** Runs in the caller's transaction. */
    IntentView deliver(WebhookEvent event, String requestId) {
        String rawPayload = toJson(event);
        String signature =
                WebhookSignature.sign(webhookSecret, Instant.now(clock).getEpochSecond(), rawPayload);
        return settleCardTopup.execute(signature, rawPayload, event, requestId);
    }

    private static String newEventId() {
        return "evt_" + UUID.randomUUID().toString().replace("-", "");
    }

    private static String toJson(WebhookEvent event) {
        String reason = event.failureReason() == null ? "null" : "\"" + JsonText.escape(event.failureReason()) + "\"";
        return "{\"eventId\":\"" + JsonText.escape(event.eventId())
                + "\",\"type\":\"" + event.type()
                + "\",\"intentId\":\"" + event.intentId()
                + "\",\"failureReason\":" + reason + "}";
    }
}
