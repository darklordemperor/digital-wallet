package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.PasswordHasher;
import com.example.wallet.application.port.out.RefreshTokenRepository;
import com.example.wallet.application.port.out.TokenService;
import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.application.port.out.WalletRepository;
import com.example.wallet.domain.exception.InvalidCredentialsException;
import com.example.wallet.domain.exception.ResourceNotFoundException;
import com.example.wallet.domain.model.User;
import com.example.wallet.domain.model.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginUseCase {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final Clock clock;

    public LoginUseCase(
            UserRepository userRepository,
            WalletRepository walletRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            Clock clock) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public AuthResult execute(String email, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail).orElseThrow(InvalidCredentialsException::new);

        if (!passwordHasher.matches(rawPassword, user.passwordHash())) {
            throw new InvalidCredentialsException();
        }

        Wallet wallet = walletRepository
                .findByUserId(user.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found for user."));

        String accessToken = tokenService.generateAccessToken(user);
        String rawRefreshToken = tokenService.generateRefreshToken();
        String refreshTokenHash = tokenService.hashRefreshToken(rawRefreshToken);
        Instant expiresAt = Instant.now(clock).plusSeconds(tokenService.refreshTokenTtlSeconds());
        refreshTokenRepository.insert(user.id(), refreshTokenHash, expiresAt);

        return new AuthResult(
                accessToken, rawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds(), user, wallet.id());
    }
}
