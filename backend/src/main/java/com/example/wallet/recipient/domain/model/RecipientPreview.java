package com.example.wallet.recipient.domain.model;

import com.example.wallet.recipient.api.RecipientRef;

/** What a sender may see about a recipient before confirming: masked name, masked address, and optional avatar. */
public record RecipientPreview(
        RecipientRef.Type type, String bankCode, String maskedValue, String maskedName, String avatarUrl) {}
