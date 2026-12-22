package com.example.wallet.domain.model;

import java.time.Instant;
import java.util.UUID;

public record MockEmail(UUID id, UUID userId, String toEmail, String subject, String body, Instant createdAt) {}
