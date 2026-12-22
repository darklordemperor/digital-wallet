package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.domain.model.User;
import java.util.UUID;

public record AuthResult(
        String accessToken, String refreshToken, String tokenType, long expiresIn, User user, UUID walletId) {}
