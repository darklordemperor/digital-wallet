package com.example.wallet.application.usecase;

import com.example.wallet.domain.model.User;
import java.util.UUID;

public record AuthResult(
        String accessToken, String refreshToken, String tokenType, long expiresIn, User user, UUID walletId) {}
