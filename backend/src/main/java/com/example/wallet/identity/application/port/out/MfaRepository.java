package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.MfaChallenge;
import com.example.wallet.identity.domain.model.UserTotp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MfaRepository {

    Optional<UserTotp> findTotp(UUID userId);

    /** Stores a new, not yet enabled secret (replacing an earlier pending one). */
    void savePendingTotp(UUID userId, String secretCiphertext);

    void enableTotp(UUID userId, Instant enabledAt);

    /** Removes the secret and every recovery code. */
    void deleteTotp(UUID userId);

    /** Atomically records {@code step} as used; false if it (or a later step) was already used. */
    boolean markStepUsed(UUID userId, long step);

    void replaceRecoveryCodes(UUID userId, List<String> codeHashes);

    /** Marks an unused code as used; false if no such unused code exists. */
    boolean useRecoveryCode(UUID userId, String codeHash, Instant usedAt);

    int countUnusedRecoveryCodes(UUID userId);

    void insertChallenge(UUID userId, String tokenHash, Instant expiresAt);

    Optional<MfaChallenge> findChallengeForUpdate(String tokenHash);

    void incrementChallengeAttempts(UUID challengeId);

    void consumeChallenge(UUID challengeId, Instant consumedAt);

    /** Deletes at most {@code limit} challenges whose {@code expires_at} is before {@code cutoff} (consumed or not). */
    int deleteChallengesExpiredBefore(Instant cutoff, int limit);
}
