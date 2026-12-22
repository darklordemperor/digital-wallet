package com.example.wallet.transfer.adapter.in.web;

import com.example.wallet.transfer.domain.model.DailyLimitStatus;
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
