package com.example.wallet.recipient.application.usecase;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.recipient.domain.model.RecipientRef;
import java.util.UUID;

/**
 * @param display masked label of the alias the sender used (e.g. {@code KBANK xxx-x-x4567-x}); {@code null} for email
 */
public record ResolvedRecipient(User user, UUID walletId, RecipientRef ref, String display) {}
