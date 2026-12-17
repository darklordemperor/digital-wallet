package com.example.wallet.application.usecase;

public record RefreshResult(String accessToken, String refreshToken, String tokenType, long expiresIn) {}
