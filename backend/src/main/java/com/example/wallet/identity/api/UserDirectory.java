package com.example.wallet.identity.api;

import java.util.Optional;
import java.util.UUID;

/** Read-only lookup of users. */
public interface UserDirectory {

    Optional<UserAccount> findById(UUID userId);

    /** {@code normalizedEmail} must be trimmed and lower case. */
    Optional<UserAccount> findByEmail(String normalizedEmail);

    /** Empty when the user does not exist or has no picture. */
    Optional<String> findAvatarUrl(UUID userId);
}
