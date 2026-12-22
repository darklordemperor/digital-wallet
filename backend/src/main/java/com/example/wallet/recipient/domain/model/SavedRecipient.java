package com.example.wallet.recipient.domain.model;

import com.example.wallet.recipient.api.RecipientRef;
import java.time.Instant;
import java.util.UUID;

/** An address book entry. Stores the alias, not the wallet: it is resolved again on every transfer. */
public record SavedRecipient(UUID id, UUID ownerUserId, RecipientRef ref, String nickname, Instant createdAt) {}
