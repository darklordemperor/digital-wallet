package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.PasswordChangeRejectedException;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChangePasswordUseCase {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public ChangePasswordUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            PasswordHasher passwordHasher,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    /**
     * Replaces the password and revokes every refresh token of the user, signing out all other devices. Access tokens
     * already issued stay valid until they expire (short TTL); the caller is expected to sign in again.
     */
    @Transactional
    public void execute(UUID userId, String currentPassword, String newPassword, String requestId) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));

        if (!passwordHasher.matches(currentPassword, user.passwordHash())) {
            throw PasswordChangeRejectedException.currentPasswordIncorrect();
        }
        if (passwordHasher.matches(newPassword, user.passwordHash())) {
            throw PasswordChangeRejectedException.unchanged();
        }

        userRepository.updatePasswordHash(userId, passwordHasher.hash(newPassword));
        int revoked = refreshTokenRepository.revokeAllActiveForUser(userId, Instant.now(clock));
        auditLogRepository.insert(new AuditLog(
                userId, "PASSWORD_CHANGED", "USER", userId, requestId, "{\"revokedTokens\":" + revoked + "}"));
    }
}
