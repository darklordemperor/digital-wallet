package com.example.wallet.transfer.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Raw facts about one transfer for building a receipt; the use case decides what each party may see. */
public record TransferReceiptRow(
        UUID transferId,
        String status,
        BigDecimal amount,
        String note,
        Instant createdAt,
        UUID senderUserId,
        String senderName,
        UUID senderWalletId,
        UUID recipientUserId,
        String recipientName,
        String recipientEmail,
        UUID recipientWalletId,
        String recipientDisplay,
        String recipientType,
        String recipientBankCode,
        String recipientValue) {}
