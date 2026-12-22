package com.example.wallet.shared.adapter.in.kafka;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferCompletedEvent(
        UUID transferId,
        UUID fromWalletId,
        UUID toWalletId,
        UUID fromUserId,
        UUID toUserId,
        String senderEmail,
        String recipientEmail,
        BigDecimal amount,
        String currency,
        Instant occurredAt) {}
