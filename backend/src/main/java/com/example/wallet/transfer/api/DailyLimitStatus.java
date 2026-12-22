package com.example.wallet.transfer.api;

import java.math.BigDecimal;
import java.time.Instant;

/** Outgoing-transfer budget of one wallet for the current business day. */
public record DailyLimitStatus(
        BigDecimal dailyLimit, boolean customLimit, BigDecimal usedToday, BigDecimal remainingToday, Instant resetsAt) {

    public boolean allows(BigDecimal amount) {
        return amount.compareTo(remainingToday) <= 0;
    }
}
