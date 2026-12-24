package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.api.MfaException;
import com.example.wallet.identity.api.StepUpCheck;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Step-up authentication: for users with 2FA on, transfers at or above {@code wallet.mfa.step-up-amount} need a
 * one-time code in the request. Users without 2FA are not affected.
 */
@Service
public class StepUpPolicy implements StepUpCheck {

    private final MfaVerifier mfaVerifier;
    private final BigDecimal threshold;

    public StepUpPolicy(MfaVerifier mfaVerifier, @Value("${wallet.mfa.step-up-amount:10000.00}") BigDecimal threshold) {
        if (threshold.signum() <= 0) {
            throw new IllegalStateException("wallet.mfa.step-up-amount must be positive");
        }
        this.mfaVerifier = mfaVerifier;
        this.threshold = threshold;
    }

    @Override
    @Transactional
    public void check(UUID userId, BigDecimal amount, String otp) {
        if (amount.compareTo(threshold) < 0 || !mfaVerifier.isEnabled(userId)) {
            return;
        }
        if (otp == null || otp.isBlank()) {
            throw MfaException.required();
        }
        if (!mfaVerifier.verify(userId, otp)) {
            throw MfaException.invalid();
        }
    }

    public BigDecimal threshold() {
        return threshold;
    }
}
