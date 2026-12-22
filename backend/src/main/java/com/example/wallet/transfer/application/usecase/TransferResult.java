package com.example.wallet.transfer.application.usecase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * @param recipientEmail set only when the sender addressed the recipient by email
 * @param recipientName masked full name of the recipient
 * @param recipientDisplay masked alias the sender used (e.g. {@code KBANK xxx-x-x4567-x}); {@code null} for email
 */
public record TransferResult(
        UUID transferId,
        UUID fromWalletId,
        UUID toWalletId,
        String recipientEmail,
        String recipientName,
        String recipientDisplay,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String note,
        String status,
        Instant createdAt) {}
