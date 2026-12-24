package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.api.MfaVerification;
import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.identity.domain.model.Totp;
import com.example.wallet.identity.domain.model.UserTotp;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Checks a one-time code for a user with 2FA enabled: a 6-digit TOTP (accepting one step of clock drift, each step
 * usable once) or one of the single-use recovery codes. Must run inside the caller's transaction.
 */
@Service
public class MfaVerifier implements MfaVerification {

    static final int DRIFT_STEPS = 1;

    private final MfaRepository mfaRepository;
    private final SecretCipher secretCipher;
    private final Clock clock;

    public MfaVerifier(MfaRepository mfaRepository, SecretCipher secretCipher, Clock clock) {
        this.mfaRepository = mfaRepository;
        this.secretCipher = secretCipher;
        this.clock = clock;
    }

    @Override
    public boolean isEnabled(UUID userId) {
        return mfaRepository.findTotp(userId).map(UserTotp::enabled).orElse(false);
    }

    @Override
    public boolean verify(UUID userId, String code) {
        UserTotp totp = mfaRepository.findTotp(userId).filter(UserTotp::enabled).orElse(null);
        if (totp == null || code == null) {
            return false;
        }
        String trimmed = code.trim();
        if (trimmed.matches("\\d{6}")) {
            return verifyTotp(totp, trimmed);
        }
        String normalized = normalizeRecoveryCode(trimmed);
        return !normalized.isEmpty()
                && mfaRepository.useRecoveryCode(userId, RequestHashUtil.sha256Hex(normalized), Instant.now(clock));
    }

    /** Checks a code against a secret that is not enabled yet (during set-up). */
    boolean verifyPending(UserTotp pending, String code) {
        return code != null && verifyTotp(pending, code.trim());
    }

    static String normalizeRecoveryCode(String code) {
        return code.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private boolean verifyTotp(UserTotp totp, String code) {
        byte[] secret = secretCipher.decrypt(totp.secretCiphertext());
        long currentStep = Totp.stepAt(Instant.now(clock).getEpochSecond());
        OptionalLong step = Totp.matchingStep(secret, code, currentStep, DRIFT_STEPS);
        // markStepUsed is atomic: a code seen twice (replay, double submit) is accepted only once.
        return step.isPresent() && mfaRepository.markStepUsed(totp.userId(), step.getAsLong());
    }
}
