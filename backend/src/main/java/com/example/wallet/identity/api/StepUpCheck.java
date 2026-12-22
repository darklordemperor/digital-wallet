package com.example.wallet.identity.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Asks users with 2FA on for a one-time code when the amount is large. */
public interface StepUpCheck {

    /** @throws MfaException if a code is needed and {@code otp} is missing or wrong */
    void check(UUID userId, BigDecimal amount, String otp);
}
