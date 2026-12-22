package com.example.wallet.shared.domain.model;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * One calendar month in Thai time, shared by the monthly summary (cache) and monthly statements (batch) so
 * both use the same boundaries: from the 1st 00:00 Asia/Bangkok (inclusive) to the next 1st 00:00
 * (exclusive). Instants, not dates, so the ledger's TIMESTAMPTZ comparison is exact.
 */
public record BangkokMonth(YearMonth month) {

    public static final ZoneId ZONE = ZoneId.of("Asia/Bangkok");

    public Instant start() {
        return month.atDay(1).atStartOfDay(ZONE).toInstant();
    }

    public Instant endExclusive() {
        return month.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant();
    }

    /** A month is closed once its last instant is in the past (in Bangkok); only closed months are final. */
    public boolean isClosed(Clock clock) {
        return !endExclusive().isAfter(clock.instant());
    }

    public static BangkokMonth previous(Clock clock) {
        return new BangkokMonth(YearMonth.now(clock.withZone(ZONE)).minusMonths(1));
    }
}
