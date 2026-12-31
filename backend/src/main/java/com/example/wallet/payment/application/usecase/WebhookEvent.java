package com.example.wallet.payment.application.usecase;

import java.util.UUID;

/** What the payment gateway reports about an intent. */
public record WebhookEvent(String eventId, String type, UUID intentId, String failureReason) {

    static final String SUCCEEDED = "payment_intent.succeeded";
    static final String FAILED = "payment_intent.failed";
}
