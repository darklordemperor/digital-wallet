package com.example.wallet.payment.application.port.out;

import com.example.wallet.payment.domain.model.CardTopupIntent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CardTopupIntentRepository {

    Optional<CardTopupIntent> findByWalletIdAndIdempotencyKey(UUID walletId, String idempotencyKey);

    Optional<CardTopupIntent> findByIdAndUserId(UUID id, UUID userId);

    Optional<CardTopupIntent> findByIdForUpdate(UUID id);

    CardTopupIntent insert(
            UUID walletId,
            UUID userId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String cardBrand,
            String cardLast4,
            int expMonth,
            int expYear,
            String holderName,
            boolean saveCard,
            String cardNickname,
            String otpHash,
            String otpRef,
            Instant expiresAt);

    int incrementOtpAttempts(UUID id);

    CardTopupIntent markSucceeded(UUID id, String providerEventId, UUID topupId);

    CardTopupIntent markFailed(UUID id, String providerEventId, String failureReason);

    CardTopupIntent markExpired(UUID id);
}
