package com.example.wallet.adapter.in.web;

import com.example.wallet.domain.model.DailyLimitStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record DailyLimitResponse(
        BigDecimal dailyLimit, boolean customLimit, BigDecimal usedToday, BigDecimal remainingToday, Instant resetsAt) {

    static DailyLimitResponse from(DailyLimitStatus status) {
        return new DailyLimitResponse(
                status.dailyLimit(),
                status.customLimit(),
                status.usedToday(),
                status.remainingToday(),
                status.resetsAt());
    }
}
