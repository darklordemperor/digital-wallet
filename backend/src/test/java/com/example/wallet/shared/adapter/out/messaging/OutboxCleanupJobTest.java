package com.example.wallet.shared.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class OutboxCleanupJobTest {

    private static final Instant NOW = Instant.parse("2026-12-18T03:30:00Z");

    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void shouldKeepDeletingWhileBatchesAreFull() {
        Instant cutoff = Instant.parse("2026-12-11T03:30:00Z");
        given(repository.deletePublishedBefore(eq(cutoff), anyInt())).willReturn(1000, 1000, 17);

        int deleted = new OutboxCleanupJob(repository, clock, 7).cleanUp();

        assertThat(deleted).isEqualTo(2017);
        then(repository).should(times(3)).deletePublishedBefore(cutoff, 1000);
    }

    @Test
    void shouldStopAfterOneEmptyBatch() {
        given(repository.deletePublishedBefore(eq(NOW.minusSeconds(86400)), anyInt()))
                .willReturn(0);

        assertThat(new OutboxCleanupJob(repository, clock, 1).cleanUp()).isZero();
    }

    @Test
    void shouldRejectRetentionBelowOneDay() {
        assertThatThrownBy(() -> new OutboxCleanupJob(repository, clock, 0)).isInstanceOf(IllegalStateException.class);
    }
}
