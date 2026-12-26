package com.example.wallet.identity.domain.model;

import java.util.UUID;

public record UserProfile(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        String nickname,
        String fullName,
        String avatarUrl,
        boolean emailVerified) {}
