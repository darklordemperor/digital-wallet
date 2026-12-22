package com.example.wallet.scheduling.domain.model;

import com.example.wallet.recipient.domain.model.RecipientRef;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

public record ScheduledTransfer(
        UUID id,
        UUID ownerUserId,
        RecipientRef recipient,
        BigDecimal amount,
        String note,
        Frequency frequency,
        Instant startAt,
        Instant nextRunAt,
        Status status,
        int runCount,
        Instant lastRunAt,
        String lastErrorCode,
        Instant createdAt,
        Instant updatedAt) {

    public enum Frequency {
        ONCE,
        DAILY,
        WEEKLY,
        MONTHLY
    }

    public enum Status {
        ACTIVE,
        PAUSED,
        CANCELLED,
        COMPLETED,
        FAILED
    }

    /**
     * First occurrence strictly after {@code after}, counted from {@code startAt} (occurrence k is
     * {@code startAt + k * frequency}, computed in UTC). Missed occurrences are skipped rather than replayed.
     * Empty for {@link Frequency#ONCE} once {@code startAt} has passed.
     */
    public static Optional<Instant> nextOccurrenceAfter(Frequency frequency, Instant startAt, Instant after) {
        if (startAt.isAfter(after)) {
            return Optional.of(startAt);
        }
        if (frequency == Frequency.ONCE) {
            return Optional.empty();
        }
        ZonedDateTime anchor = startAt.atZone(ZoneOffset.UTC);
        long k = estimateSteps(frequency, startAt, after);
        Instant candidate = occurrence(frequency, anchor, k);
        // The estimate can be off by one around month lengths; walk to the first occurrence > after.
        while (!candidate.isAfter(after)) {
            k++;
            candidate = occurrence(frequency, anchor, k);
        }
        while (k > 1 && occurrence(frequency, anchor, k - 1).isAfter(after)) {
            k--;
            candidate = occurrence(frequency, anchor, k);
        }
        return Optional.of(candidate);
    }

    private static long estimateSteps(Frequency frequency, Instant startAt, Instant after) {
        long seconds = after.getEpochSecond() - startAt.getEpochSecond();
        return switch (frequency) {
            case DAILY -> seconds / 86_400;
            case WEEKLY -> seconds / 604_800;
            case MONTHLY -> seconds / 2_629_746; // average month
            case ONCE -> 0;
        };
    }

    private static Instant occurrence(Frequency frequency, ZonedDateTime anchor, long k) {
        return switch (frequency) {
            case DAILY -> anchor.plusDays(k).toInstant();
            case WEEKLY -> anchor.plusWeeks(k).toInstant();
            case MONTHLY -> anchor.plusMonths(k).toInstant();
            case ONCE -> anchor.toInstant();
        };
    }
}
