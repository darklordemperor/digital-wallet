package com.example.wallet.transfer.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A transfer together with how the sender addressed the recipient; the recipient fields are null on old rows. */
public record SentTransfer(
        UUID transferId,
        UUID fromWalletId,
        UUID toWalletId,
        String status,
        BigDecimal amount,
        String note,
        Instant createdAt,
        String recipientDisplay,
        String recipientType,
        String recipientBankCode,
        String recipientValue) {}
