package com.example.wallet.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wallet.security")
public record JwtProperties(String jwtSecret, long accessTokenTtlSeconds, long refreshTokenTtlSeconds) {}
