package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.EmailLinkInvalidException;
import com.example.wallet.identity.domain.model.EmailLinkPurpose;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.notification.api.EmailSender;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A new password for somebody who can read the emails of the account. Two-factor authentication stays on. */
@Service
public class ResetPasswordUseCase {

    private final UserRepository userRepository;
    private final EmailLinks emailLinks;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailSender emailSender;
    private final AuditTrail auditTrail;
    private final Clock clock;

    public ResetPasswordUseCase(
            UserRepository userRepository,
            EmailLinks emailLinks,
            PasswordHasher passwordHasher,
            RefreshTokenRepository refreshTokenRepository,
            EmailSender emailSender,
            AuditTrail auditTrail,
            Clock clock) {
        this.userRepository = userRepository;
        this.emailLinks = emailLinks;
        this.passwordHasher = passwordHasher;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailSender = emailSender;
        this.auditTrail = auditTrail;
        this.clock = clock;
    }

    /**
     * Sends the link if there is such an account. The caller must not tell anybody whether that was the case, not even
     * by the time it takes.
     */
    @Transactional
    public void request(String email, String requestId) {
        User user = userRepository
                .findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElse(null);
        if (user == null) {
            return;
        }
        emailLinks
                .create(user.id(), EmailLinkPurpose.RESET_PASSWORD, "/auth/reset")
                .ifPresent(link -> {
                    emailSender.sendOutside(
                            user.id(),
                            user.email(),
                            "Set a new password",
                            "Somebody asked for a new password for your Digital Wallet. To choose one, open:\n\n" + link
                                    + "\n\nThe link works once, for "
                                    + EmailLinkPurpose.RESET_PASSWORD.validity().toMinutes()
                                    + " minutes. If it was not you, ignore this email. Your password stays the same.");
                    audit(user.id(), "PASSWORD_RESET_REQUESTED", requestId, "{}");
                });
    }

    @Transactional
    public void reset(String token, String newPassword, String requestId) {
        UUID userId = emailLinks.redeem(token, EmailLinkPurpose.RESET_PASSWORD);
        User user = userRepository.findById(userId).orElseThrow(EmailLinkInvalidException::new);
        Instant now = Instant.now(clock);

        userRepository.updatePasswordHash(userId, passwordHasher.hash(newPassword));
        // The link came by email, so this also proves the address. And whoever locked the account out, it was not the
        // owner of the new password.
        userRepository.markEmailVerified(userId, now);
        userRepository.resetFailedLogins(userId);
        emailLinks.cancelOpen(userId, EmailLinkPurpose.RESET_PASSWORD);
        int revoked = refreshTokenRepository.revokeAllActiveForUser(userId, now);

        emailSender.sendOutside(
                userId,
                user.email(),
                "Your password was changed",
                "The password of your Digital Wallet was changed, and all devices were signed out.\n\n"
                        + "If it was not you, somebody can read your emails. Change the password of your email account"
                        + " first, then ask for a new password here.");
        audit(userId, "PASSWORD_RESET", requestId, "{\"revokedTokens\":" + revoked + "}");
    }

    private void audit(UUID userId, String action, String requestId, String metadata) {
        auditTrail.record(new AuditLog(userId, action, "USER", userId, requestId, metadata));
    }
}
