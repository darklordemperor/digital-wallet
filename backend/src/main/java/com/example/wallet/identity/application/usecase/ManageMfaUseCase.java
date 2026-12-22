package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.MfaException;
import com.example.wallet.identity.domain.exception.MfaStateException;
import com.example.wallet.identity.domain.exception.PasswordChangeRejectedException;
import com.example.wallet.identity.domain.model.Totp;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.identity.domain.model.UserTotp;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Set-up, confirmation and removal of TOTP two-factor authentication for the signed-in user. */
@Service
public class ManageMfaUseCase {

    public static final String ISSUER = "Digital Wallet";
    static final int RECOVERY_CODE_COUNT = 10;

    private final MfaRepository mfaRepository;
    private final SecretCipher secretCipher;
    private final MfaVerifier mfaVerifier;
    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final AuditLogRepository auditLogRepository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public ManageMfaUseCase(
            MfaRepository mfaRepository,
            SecretCipher secretCipher,
            MfaVerifier mfaVerifier,
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            AuditLogRepository auditLogRepository,
            Clock clock) {
        this.mfaRepository = mfaRepository;
        this.secretCipher = secretCipher;
        this.mfaVerifier = mfaVerifier;
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    public record Status(boolean enabled, int recoveryCodesRemaining) {}

    public record Setup(String secret, String otpauthUri) {}

    @Transactional(readOnly = true)
    public Status status(UUID userId) {
        boolean enabled = mfaVerifier.isEnabled(userId);
        return new Status(enabled, enabled ? mfaRepository.countUnusedRecoveryCodes(userId) : 0);
    }

    /** Creates a new pending secret. The caller shows it (QR code) once; it only takes effect after {@link #enable}. */
    @Transactional
    public Setup setup(UUID userId) {
        User user = user(userId);
        if (mfaVerifier.isEnabled(userId)) {
            throw new MfaStateException("MFA_ALREADY_ENABLED", "Two-factor authentication is already on.");
        }
        byte[] secret = new byte[Totp.SECRET_BYTES];
        random.nextBytes(secret);
        mfaRepository.savePendingTotp(userId, secretCipher.encrypt(secret));
        String base32 = Totp.base32Encode(secret);
        return new Setup(base32, Totp.otpauthUri(ISSUER, user.email(), base32));
    }

    /** Confirms set-up with a code from the app and returns the recovery codes, shown to the user only now. */
    @Transactional
    public List<String> enable(UUID userId, String code, String requestId) {
        UserTotp pending = mfaRepository
                .findTotp(userId)
                .orElseThrow(() -> new MfaStateException("MFA_SETUP_REQUIRED", "Start two-factor set-up first."));
        if (pending.enabled()) {
            throw new MfaStateException("MFA_ALREADY_ENABLED", "Two-factor authentication is already on.");
        }
        if (!mfaVerifier.verifyPending(pending, code)) {
            throw MfaException.invalid();
        }
        mfaRepository.enableTotp(userId, Instant.now(clock));
        List<String> codes = generateRecoveryCodes();
        mfaRepository.replaceRecoveryCodes(
                userId,
                codes.stream()
                        .map(c -> RequestHashUtil.sha256Hex(MfaVerifier.normalizeRecoveryCode(c)))
                        .toList());
        auditLogRepository.insert(new AuditLog(userId, "MFA_ENABLED", "USER", userId, requestId, null));
        return codes;
    }

    /** Needs the password and a current code (or a recovery code), so a stolen session alone cannot turn 2FA off. */
    @Transactional
    public void disable(UUID userId, String password, String code, String requestId) {
        User user = user(userId);
        if (!passwordHasher.matches(password, user.passwordHash())) {
            throw PasswordChangeRejectedException.currentPasswordIncorrect();
        }
        if (!mfaVerifier.isEnabled(userId)) {
            throw new MfaStateException("MFA_NOT_ENABLED", "Two-factor authentication is not on.");
        }
        if (!mfaVerifier.verify(userId, code)) {
            throw MfaException.invalid();
        }
        mfaRepository.deleteTotp(userId);
        auditLogRepository.insert(new AuditLog(userId, "MFA_DISABLED", "USER", userId, requestId, null));
    }

    private User user(UUID userId) {
        return userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
    }

    private List<String> generateRecoveryCodes() {
        List<String> codes = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            byte[] bytes = new byte[7];
            random.nextBytes(bytes);
            String text = Totp.base32Encode(bytes).substring(0, 10);
            codes.add(text.substring(0, 5) + "-" + text.substring(5));
        }
        return codes;
    }
}
