package com.example.wallet.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PurgeMfaChallengesUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:45:00Z");

    private final MfaRepository repository = mock(MfaRepository.class);

    @Test
    void shouldDeleteRowsOlderThanTheGracePeriod() {
        given(repository.deleteChallengesExpiredBefore(Instant.parse("2026-12-18T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(3);

        assertThat(useCase(Duration.ofHours(24)).run()).isEqualTo(3);
    }

    @Test
    void shouldAcceptTheSmallestAllowedConfiguration() {
        given(repository.deleteChallengesExpiredBefore(Instant.parse("2026-12-19T03:45:00Z"), BatchDelete.BATCH_SIZE))
                .willReturn(1);

        assertThat(useCase(Duration.ZERO).run()).isEqualTo(1);
    }

    @Test
    void shouldRejectInvalidConfiguration() {
        assertThatThrownBy(() -> useCase(Duration.ofHours(-1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("challenge-grace");
    }

    private PurgeMfaChallengesUseCase useCase(Duration grace) {
        return new PurgeMfaChallengesUseCase(repository, Clock.fixed(NOW, ZoneOffset.UTC), grace);
    }
}
