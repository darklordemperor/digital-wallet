package com.example.wallet.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/** A generated monthly statement (PDF kept private; served only to the wallet owner). */
public record MonthlyStatement(
        UUID id,
        UUID walletId,
        UUID userId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        long entryCount,
        byte[] pdf,
        Long jobExecutionId,
        Instant createdAt) {}
