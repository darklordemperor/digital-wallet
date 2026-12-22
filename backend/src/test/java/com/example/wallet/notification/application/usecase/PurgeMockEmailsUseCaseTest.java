package com.example.wallet.notification.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.wallet.notification.application.port.out.MockMailboxRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PurgeMockEmailsUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:45:00Z");

    private final MockMailboxRepository repository = mock(MockMailboxRepository.class);

    @Test
    void shouldDeleteRowsOlderThanTheRetentionPeriod() {
        given(repository.deleteCreatedBefore(Instant.parse("2026-11-19T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(3);

        assertThat(useCase(Duration.ofDays(30)).run()).isEqualTo(3);
    }

    @Test
    void shouldAcceptTheSmallestAllowedConfiguration() {
        given(repository.deleteCreatedBefore(Instant.parse("2026-12-18T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(1);

        assertThat(useCase(Duration.ofDays(1)).run()).isEqualTo(1);
    }

    @Test
    void shouldRejectInvalidConfiguration() {
        assertThatThrownBy(() -> useCase(Duration.ofHours(12)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mock-email-retention");
    }

    private PurgeMockEmailsUseCase useCase(Duration retention) {
        return new PurgeMockEmailsUseCase(repository, Clock.fixed(NOW, ZoneOffset.UTC), retention);
    }
}
