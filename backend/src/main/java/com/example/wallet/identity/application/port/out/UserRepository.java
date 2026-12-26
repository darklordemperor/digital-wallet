package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.identity.domain.model.UserProfile;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    Optional<User> findByEmail(String normalizedEmail);

    Optional<User> findById(UUID id);

    /** The users with these ids, in no particular order; unknown ids are left out. */
    List<User> findByIds(Collection<UUID> ids);

    User insert(String normalizedEmail, String passwordHash, String fullName);

    /** Returns the lock expiry if the account has one recorded (it may already be in the past). */
    Optional<Instant> findLockedUntil(UUID userId);

    /**
     * Atomically counts one failed login. When the count reaches {@code maxAttempts} the account is locked until
     * {@code lockUntil} and the counter resets.
     *
     * @return {@code true} if this failure locked the account
     */
    boolean recordFailedLogin(UUID userId, int maxAttempts, Instant lockUntil);

    void resetFailedLogins(UUID userId);

    /** Keeps the first time if the address is verified already. */
    void markEmailVerified(UUID userId, Instant now);

    void updatePasswordHash(UUID userId, String passwordHash);

    Optional<UserProfile> findProfileById(UUID userId);

    UserProfile updateProfile(
            UUID userId, String firstName, String lastName, String nickname, String fullName, String avatarUrl);
}
