package com.example.wallet.recipient.api;

import com.example.wallet.identity.api.UserAccount;
import java.util.UUID;

/**
 * @param display masked label of the alias the sender used (e.g. {@code KBANK xxx-x-x4567-x}); {@code null} for email
 */
public record ResolvedRecipient(UserAccount user, UUID walletId, RecipientRef ref, String display) {}
