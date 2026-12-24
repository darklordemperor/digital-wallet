package com.example.wallet.recipient.api;

/** Validates and normalizes recipient addresses (email, PromptPay phone, bank account) and resolves them to users. */
public interface RecipientDirectory {

    /** Validates the raw input and returns its normalized form. */
    RecipientRef normalize(RecipientRef.Type type, String rawBankCode, String rawValue);

    /** Fails with {@code RECIPIENT_NOT_FOUND} if nobody owns the address. */
    ResolvedRecipient resolve(RecipientRef ref);

    /** Masked label, e.g. {@code KBANK xxx-x-x4567-x} or {@code PromptPay 081-xxx-5678}. */
    String display(RecipientRef ref);
}
