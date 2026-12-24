package com.example.notification.domain;

import java.util.UUID;

public record AuthenticatedUser(UUID userId, String role) {}
