package com.example.wallet.admin.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Read model for the admin wallet list: a wallet joined with its owner. */
public record AdminWalletView(
        UUID walletId,
        UUID userId,
        String email,
        String fullName,
        String role,
        BigDecimal balance,
        String currency,
        String status,
        BigDecimal dailyTransferLimit,
        Instant updatedAt) {}
