package com.example.wallet.transfer.api;

import java.math.BigDecimal;
import java.time.Instant;

public record DailyLimitResponse(
        BigDecimal dailyLimit, boolean customLimit, BigDecimal usedToday, BigDecimal remainingToday, Instant resetsAt) {

    public static DailyLimitResponse from(DailyLimitStatus status) {
        return new DailyLimitResponse(
                status.dailyLimit(),
                status.customLimit(),
                status.usedToday(),
                status.remainingToday(),
                status.resetsAt());
    }
}
