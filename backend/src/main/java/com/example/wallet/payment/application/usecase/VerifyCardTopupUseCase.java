package com.example.wallet.payment.application.usecase;

import com.example.wallet.identity.api.MfaException;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Second step of a card top-up: checks the 3DS code. The mock payment gateway then reports the result with the same
 * signed webhook that a real one would send. A wrong or expired code is committed, not rolled back.
 */
@Service
public class VerifyCardTopupUseCase {

    private static final int MAX_OTP_ATTEMPTS = 5;

    private final UserDirectory userDirectory;
    private final CardTopupIntentRepository intentRepository;
    private final MockPaymentGateway paymentGateway;
    private final Clock clock;

    public VerifyCardTopupUseCase(
            UserDirectory userDirectory,
            CardTopupIntentRepository intentRepository,
            MockPaymentGateway paymentGateway,
            Clock clock) {
        this.userDirectory = userDirectory;
        this.intentRepository = intentRepository;
        this.paymentGateway = paymentGateway;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = MfaException.class)
    public IntentView execute(UUID userId, UUID intentId, String rawOtp, boolean simulateDecline, String requestId) {
        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        CardTopupIntent intent = intentRepository
                .findByIdForUpdate(intentId)
                .filter(i -> i.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("TOPUP_INTENT_NOT_FOUND", "Top-up intent not found."));

        if (!"PENDING_3DS".equals(intent.status())) {
            return IntentView.of(intent, user.email(), null);
        }

        if (Instant.now(clock).isAfter(intent.expiresAt())) {
            intentRepository.markExpired(intent.id());
            throw new MfaException("OTP_EXPIRED", "3DS code has expired. Start a new top-up.");
        }

        if (simulateDecline) {
            return paymentGateway.reportDeclined(
                    intent.id(), "Card declined by issuing bank (simulated 3DS failure).", requestId);
        }
        checkCode(intent, rawOtp);
        return paymentGateway.reportPaid(intent.id(), requestId);
    }

    private void checkCode(CardTopupIntent intent, String rawOtp) {
        if (intent.otpAttempts() >= MAX_OTP_ATTEMPTS) {
            intentRepository.markFailed(intent.id(), null, "Maximum 3DS attempts exceeded.");
            throw new MfaException("OTP_INVALID", "Too many wrong 3DS codes. Start a new top-up.");
        }
        String code = rawOtp == null ? "" : rawOtp.trim();
        String candidateHash = RequestHashUtil.sha256Hex(intent.otpRef() + ":" + code);
        if (!candidateHash.equals(intent.otpHash())) {
            int attempts = intentRepository.incrementOtpAttempts(intent.id());
            if (attempts >= MAX_OTP_ATTEMPTS) {
                intentRepository.markFailed(intent.id(), null, "Maximum 3DS attempts exceeded.");
            }
            throw new MfaException("OTP_INVALID", "Invalid 3DS verification code.");
        }
    }
}
