package com.example.wallet.reporting.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Totals of one wallet's ledger for one closed Bangkok month. Serializable because it is stored in the
 * report cache (Redis); it is a report only, never used to authorize a transfer or an OTP.
 */
public record MonthlySummary(
        UUID walletId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        BigDecimal topups,
        long entryCount,
        Instant computedAt)
        implements Serializable {}
