package com.example.wallet.recipient.domain.model;

import com.example.wallet.recipient.api.RecipientRef;
import java.time.Instant;
import java.util.UUID;

/** A phone number or bank account a user linked to their wallet so others can pay them with it (mock PromptPay). */
public record PaymentAlias(UUID id, UUID walletId, RecipientRef ref, Instant createdAt) {}
