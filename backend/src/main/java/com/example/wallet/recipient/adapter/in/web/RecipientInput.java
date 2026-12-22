package com.example.wallet.recipient.adapter.in.web;

import com.example.wallet.recipient.domain.model.RecipientRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A recipient address in a request body. Format rules per type are checked by {@code RecipientDirectory}. */
public record RecipientInput(
        @NotNull RecipientRef.Type type,
        @Size(max = 3) String bankCode,
        @NotBlank @Size(max = 255) String value) {}
