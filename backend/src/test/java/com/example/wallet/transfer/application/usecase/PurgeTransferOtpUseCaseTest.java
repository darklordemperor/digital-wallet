package com.example.wallet.transfer.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.wallet.shared.application.usecase.BatchDelete;
import com.example.wallet.transfer.application.port.out.TransferOtpRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PurgeTransferOtpUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:45:00Z");

    private final TransferOtpRepository repository = mock(TransferOtpRepository.class);

    @Test
    void shouldDeleteRowsOlderThanTheGracePeriod() {
        given(repository.deleteExpiredBefore(Instant.parse("2026-12-18T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(3);

        assertThat(useCase(Duration.ofHours(24)).run()).isEqualTo(3);
    }

    @Test
    void shouldAcceptTheSmallestAllowedConfiguration() {
        given(repository.deleteExpiredBefore(Instant.parse("2026-12-19T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(1);

        assertThat(useCase(Duration.ZERO).run()).isEqualTo(1);
    }

    @Test
    void shouldRejectInvalidConfiguration() {
        assertThatThrownBy(() -> useCase(Duration.ofHours(-1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("challenge-grace");
    }

    private PurgeTransferOtpUseCase useCase(Duration grace) {
        return new PurgeTransferOtpUseCase(repository, Clock.fixed(NOW, ZoneOffset.UTC), grace);
    }
}
