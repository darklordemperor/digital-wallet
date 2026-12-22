package com.example.wallet.payment.application.usecase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TopupResult(
        UUID topupId, UUID walletId, BigDecimal amount, BigDecimal balanceAfter, String status, Instant createdAt) {}
