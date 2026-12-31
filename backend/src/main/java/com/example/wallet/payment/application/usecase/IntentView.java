package com.example.wallet.payment.application.usecase;

import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.payment.domain.model.CardValidator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A card top-up as its owner and the payment gateway see it. */
public record IntentView(
        UUID intentId,
        String status,
        BigDecimal amount,
        String cardBrand,
        String cardLast4,
        int expMonth,
        int expYear,
        String holderName,
        String otpReference,
        String maskedEmail,
        Instant expiresAt,
        String providerEventId,
        String failureReason,
        UUID topupId,
        BigDecimal balanceAfter) {

    static IntentView of(CardTopupIntent i, String email, BigDecimal balanceAfter) {
        return new IntentView(
                i.id(),
                i.status(),
                i.amount(),
                i.cardBrand(),
                i.cardLast4(),
                i.expMonth(),
                i.expYear(),
                i.holderName(),
                i.otpRef(),
                CardValidator.maskEmail(email),
                i.expiresAt(),
                i.providerEventId(),
                i.failureReason(),
                i.topupId(),
                balanceAfter);
    }
}
