package com.example.wallet.identity.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Read-only lookup of users. */
public interface UserDirectory {

    Optional<UserAccount> findById(UUID userId);

    /** Accounts by user id; unknown ids are left out. */
    Map<UUID, UserAccount> findByIds(Collection<UUID> userIds);

    /** {@code normalizedEmail} must be trimmed and lower case. */
    Optional<UserAccount> findByEmail(String normalizedEmail);

    /** Empty when the user does not exist or has no picture. */
    Optional<String> findAvatarUrl(UUID userId);
}
