package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegisterUseCase {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final Clock clock;

    public RegisterUseCase(
            UserRepository userRepository,
            WalletRepository walletRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            Clock clock) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public AuthResult execute(String email, String rawPassword, String fullName, String requestId) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }

        String passwordHash = passwordHasher.hash(rawPassword);
        User user = userRepository.insert(normalizedEmail, passwordHash, fullName.trim());
        Wallet wallet = walletRepository.insert(user.id());

        String accessToken = tokenService.generateAccessToken(user);
        String rawRefreshToken = tokenService.generateRefreshToken();
        String refreshTokenHash = tokenService.hashRefreshToken(rawRefreshToken);
        Instant expiresAt = Instant.now(clock).plusSeconds(tokenService.refreshTokenTtlSeconds());
        refreshTokenRepository.insert(user.id(), refreshTokenHash, expiresAt);

        String metadataJson = "{\"walletId\":\"" + wallet.id() + "\"}";
        auditLogRepository.insert(
                new AuditLog(user.id(), "USER_REGISTERED", "USER", user.id(), requestId, metadataJson));

        return new AuthResult(
                accessToken, rawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds(), user, wallet.id());
    }
}
