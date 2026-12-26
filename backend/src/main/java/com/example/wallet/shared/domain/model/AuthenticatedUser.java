package com.example.wallet.shared.domain.model;

import java.util.UUID;

/** @param sessionId the sign-in the access token belongs to; null for tokens of an older version */
public record AuthenticatedUser(UUID userId, String email, String role, UUID sessionId) {}
