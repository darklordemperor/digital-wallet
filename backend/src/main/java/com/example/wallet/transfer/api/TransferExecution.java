package com.example.wallet.transfer.api;

import com.example.wallet.recipient.api.RecipientRef;
import java.math.BigDecimal;
import java.util.UUID;

/** Transfers started by the server, such as scheduled runs. */
public interface TransferExecution {

    /**
     * Moves the money in one transaction without asking for a step-up code. {@code recipient} must be normalized.
     * Repeating the same {@code idempotencyKey} returns the first result and moves nothing.
     */
    TransferResult execute(
            UUID senderUserId,
            String idempotencyKey,
            RecipientRef recipient,
            BigDecimal amount,
            String note,
            String requestId);
}
