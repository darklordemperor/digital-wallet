package com.example.wallet.identity.application.usecase;

public record RefreshResult(String accessToken, String refreshToken, String tokenType, long expiresIn) {}
