package com.example.wallet.transfer.application.port.out;

import com.example.wallet.transfer.domain.model.TransferOtpChallenge;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface TransferOtpRepository {

    UUID newId();

    void insert(UUID id, UUID userId, String codeHash, String fingerprint, String reference, Instant expiresAt);

    Optional<TransferOtpChallenge> findForUpdate(UUID id, UUID userId);

    void incrementAttempts(UUID id);

    void consume(UUID id, Instant at);

    /** Deletes at most {@code limit} challenges whose {@code expires_at} is before {@code cutoff} (consumed or not). */
    int deleteExpiredBefore(Instant cutoff, int limit);
}
