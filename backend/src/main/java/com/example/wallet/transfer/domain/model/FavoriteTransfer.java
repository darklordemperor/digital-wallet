package com.example.wallet.transfer.domain.model;

import com.example.wallet.recipient.domain.model.RecipientRef;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A transfer the user wants to repeat from the dashboard: recipient, amount and note. */
public record FavoriteTransfer(
        UUID id,
        UUID ownerUserId,
        RecipientRef recipient,
        String recipientName,
        BigDecimal amount,
        String note,
        String nickname,
        Instant createdAt) {}
