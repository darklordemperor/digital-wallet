package com.example.wallet.scheduling.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.scheduling.domain.model.ScheduledTransfer.Frequency;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ScheduledTransferTest {

    private static Instant t(String iso) {
        return Instant.parse(iso);
    }

    @Test
    void futureStartIsTheFirstOccurrenceForEveryFrequency() {
        for (Frequency f : Frequency.values()) {
            assertThat(ScheduledTransfer.nextOccurrenceAfter(f, t("2027-01-10T09:00:00Z"), t("2027-01-01T00:00:00Z")))
                    .contains(t("2027-01-10T09:00:00Z"));
        }
    }

    @Test
    void oneTimeScheduleHasNoOccurrenceOnceItsStartPassed() {
        assertThat(ScheduledTransfer.nextOccurrenceAfter(
                        Frequency.ONCE, t("2027-01-10T09:00:00Z"), t("2027-01-10T09:00:00Z")))
                .isEmpty();
    }

    @Test
    void dailySkipsMissedOccurrencesAndIsStrictlyAfter() {
        Instant start = t("2027-01-01T09:00:00Z");
        assertThat(ScheduledTransfer.nextOccurrenceAfter(Frequency.DAILY, start, t("2027-01-05T08:59:59Z")))
                .contains(t("2027-01-05T09:00:00Z"));
        // Exactly on an occurrence -> the following one.
        assertThat(ScheduledTransfer.nextOccurrenceAfter(Frequency.DAILY, start, t("2027-01-05T09:00:00Z")))
                .contains(t("2027-01-06T09:00:00Z"));
    }

    @Test
    void weeklyKeepsTheWeekday() {
        assertThat(ScheduledTransfer.nextOccurrenceAfter(
                        Frequency.WEEKLY, t("2027-01-04T09:00:00Z"), t("2027-01-20T00:00:00Z")))
                .contains(t("2027-01-25T09:00:00Z"));
    }

    @Test
    void monthlyFromMonthEndClampsWithoutDrifting() {
        Instant start = t("2027-01-31T09:00:00Z");
        assertThat(ScheduledTransfer.nextOccurrenceAfter(Frequency.MONTHLY, start, t("2027-02-01T00:00:00Z")))
                .contains(t("2027-02-28T09:00:00Z"));
        // March is computed from the anchor (31st), not from Feb 28.
        assertThat(ScheduledTransfer.nextOccurrenceAfter(Frequency.MONTHLY, start, t("2027-02-28T09:00:00Z")))
                .contains(t("2027-03-31T09:00:00Z"));
        assertThat(ScheduledTransfer.nextOccurrenceAfter(Frequency.MONTHLY, start, t("2029-12-31T09:00:00Z")))
                .contains(t("2030-01-31T09:00:00Z"));
    }
}
