package com.example.wallet.identity.api;

import java.util.UUID;

/** Checks one-time codes of users with 2FA on. Must run inside the caller's transaction. */
public interface MfaVerification {

    boolean isEnabled(UUID userId);

    /** True if {@code code} is a valid, unused TOTP or recovery code. Consumes it on success. */
    boolean verify(UUID userId, String code);
}
