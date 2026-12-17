package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.RefreshTokenRepository;
import com.example.wallet.application.port.out.TokenService;
import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.domain.model.RefreshToken;
import com.example.wallet.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final Clock clock;

    public RefreshTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            TokenService tokenService,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public RefreshResult execute(String rawRefreshToken) {
        Instant now = Instant.now(clock);
        String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);

        RefreshToken stored = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);

        if (stored.isRevoked() || stored.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

        refreshTokenRepository.revoke(stored.id(), now);

        String newAccessToken = tokenService.generateAccessToken(user);
        String newRawRefreshToken = tokenService.generateRefreshToken();
        String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
        Instant newExpiresAt = now.plusSeconds(tokenService.refreshTokenTtlSeconds());
        refreshTokenRepository.insert(user.id(), newRefreshTokenHash, newExpiresAt);

        return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
    }
}
