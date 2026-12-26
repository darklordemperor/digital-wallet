package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.domain.model.NewRefreshToken;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Starts a session once the user has proven who they are. Runs in the caller's transaction. */
@Component
public class SessionStarter {

    private static final int MAX_USER_AGENT = 255;

    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenService tokenService;
    private final WalletAccounts walletAccounts;
    private final Clock clock;

    public SessionStarter(
            RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService,
            WalletAccounts walletAccounts,
            Clock clock) {
        this.walletAccounts = walletAccounts;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    public AuthResult start(User user, String userAgent) {
        Wallet wallet = walletAccounts
                .findByUserId(user.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found for user."));
        Instant now = Instant.now(clock);
        UUID sessionId = UUID.randomUUID();
        String refreshToken = tokenService.generateRefreshToken();
        refreshTokenRepository.insert(new NewRefreshToken(
                user.id(),
                tokenService.hashRefreshToken(refreshToken),
                tokenService.refreshTokenExpiry(now, now),
                sessionId,
                now,
                now,
                shorten(userAgent)));
        return new AuthResult(
                tokenService.generateAccessToken(user, sessionId),
                refreshToken,
                "Bearer",
                tokenService.accessTokenTtlSeconds(),
                user,
                wallet.id());
    }

    private static String shorten(String userAgent) {
        return userAgent == null || userAgent.length() <= MAX_USER_AGENT
                ? userAgent
                : userAgent.substring(0, MAX_USER_AGENT);
    }
}
