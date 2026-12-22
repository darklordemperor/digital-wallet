package com.example.wallet.risk.api;

import java.time.Instant;
import java.util.UUID;

public record RiskAlert(
        UUID id,
        UUID userId,
        String userEmail,
        UUID walletId,
        UUID transferId,
        String ruleCode,
        String severity,
        String summary,
        String status,
        UUID resolvedBy,
        Instant resolvedAt,
        Instant createdAt) {

    public RiskAlert withUserEmail(String email) {
        return new RiskAlert(
                id,
                userId,
                email,
                walletId,
                transferId,
                ruleCode,
                severity,
                summary,
                status,
                resolvedBy,
                resolvedAt,
                createdAt);
    }
}
