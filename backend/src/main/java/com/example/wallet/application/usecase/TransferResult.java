package com.example.wallet.application.usecase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResult(
        UUID transferId,
        UUID fromWalletId,
        UUID toWalletId,
        String recipientEmail,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String note,
        String status,
        Instant createdAt) {}
