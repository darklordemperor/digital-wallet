package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.Passkey;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasskeyRepository {

    /** {@code userId} is null for a sign-in. */
    void insertChallenge(byte[] challenge, UUID userId, Instant expiresAt);

    /** Deletes the challenge. True if it existed for exactly this user (or null) and was still valid. */
    boolean redeemChallenge(byte[] challenge, UUID userId, Instant now);

    int deleteChallengesExpiredBefore(Instant cutoff, int limit);

    /** Returns false if this passkey is registered already. */
    boolean insert(UUID userId, byte[] credentialId, byte[] publicKey, long signCount, boolean backedUp, String name);

    /** Locks the row, so that two sign-ins with one key check the counter one after the other. */
    Optional<Passkey> findForUpdate(byte[] credentialId);

    List<Passkey> findByUser(UUID userId);

    void markUsed(UUID id, long signCount, boolean backedUp, Instant at);

    boolean delete(UUID id, UUID userId);
}
