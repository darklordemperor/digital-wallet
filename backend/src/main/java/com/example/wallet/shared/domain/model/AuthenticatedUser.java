package com.example.wallet.shared.domain.model;

import java.util.UUID;

public record AuthenticatedUser(UUID userId, String email, String role) {}
