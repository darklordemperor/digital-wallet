package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.EmailLinkPurpose;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface EmailLinkRepository {

    void insert(UUID userId, EmailLinkPurpose purpose, String tokenHash, Instant expiresAt);

    boolean wasIssuedSince(UUID userId, EmailLinkPurpose purpose, Instant since);

    /** Uses the link up and returns its user. Of two calls at the same time only one gets the user. */
    Optional<UUID> redeem(String tokenHash, EmailLinkPurpose purpose, Instant now);

    /** Uses up all other links of this kind. */
    void cancelOpen(UUID userId, EmailLinkPurpose purpose, Instant now);

    int deleteExpiredBefore(Instant cutoff, int limit);
}
