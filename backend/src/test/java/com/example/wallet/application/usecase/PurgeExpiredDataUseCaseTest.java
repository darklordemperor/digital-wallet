package com.example.wallet.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;

import com.example.wallet.application.port.out.ExpiredDataRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PurgeExpiredDataUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:45:00Z");

    private final ExpiredDataRepository repository = mock(ExpiredDataRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void shouldUseGraceForChallengesAndRetentionForEmails() {
        Instant challengeCutoff = Instant.parse("2026-12-18T03:45:00Z");
        Instant emailCutoff = Instant.parse("2026-11-19T03:45:00Z");
        given(repository.deleteTransferOtpChallengesExpiredBefore(eq(challengeCutoff), anyInt()))
                .willReturn(3);
        given(repository.deleteMfaChallengesExpiredBefore(eq(challengeCutoff), anyInt()))
                .willReturn(2);
        given(repository.deleteMockEmailsCreatedBefore(eq(emailCutoff), anyInt()))
                .willReturn(5);

        PurgeExpiredDataUseCase.PurgeReport report =
                useCase(Duration.ofHours(24), Duration.ofDays(30)).run();

        assertThat(report).isEqualTo(new PurgeExpiredDataUseCase.PurgeReport(3, 2, 5));
        assertThat(report.transferOtpChallenges()).isEqualTo(3);
        assertThat(report.mfaChallenges()).isEqualTo(2);
        assertThat(report.mockEmails()).isEqualTo(5);
        assertThat(report.total()).isEqualTo(10);
    }

    @Test
    void shouldKeepDeletingWhileBatchesAreFull() {
        given(repository.deleteTransferOtpChallengesExpiredBefore(any(), anyInt()))
                .willReturn(1000, 1000, 4);

        PurgeExpiredDataUseCase.PurgeReport report =
                useCase(Duration.ofHours(24), Duration.ofDays(30)).run();

        assertThat(report.transferOtpChallenges()).isEqualTo(2004);
        then(repository)
                .should(times(3))
                .deleteTransferOtpChallengesExpiredBefore(any(), eq(PurgeExpiredDataUseCase.BATCH_SIZE));
        then(repository).should(times(1)).deleteMfaChallengesExpiredBefore(any(), anyInt());
    }

    @Test
    void shouldRejectInvalidConfiguration() {
        assertThatThrownBy(() -> useCase(Duration.ofHours(-1), Duration.ofDays(30)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("challenge-grace");
        assertThatThrownBy(() -> useCase(Duration.ofHours(24), Duration.ofHours(12)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mock-email-retention");
    }

    @Test
    void shouldAcceptTheSmallestAllowedConfiguration() {
        Instant cutoff = NOW.minus(Duration.ofDays(1));
        given(repository.deleteMockEmailsCreatedBefore(eq(cutoff), anyInt())).willReturn(1);

        // Zero grace and exactly one day of email retention are both valid.
        PurgeExpiredDataUseCase.PurgeReport report =
                useCase(Duration.ZERO, Duration.ofDays(1)).run();

        assertThat(report.mockEmails()).isEqualTo(1);
        then(repository).should().deleteTransferOtpChallengesExpiredBefore(NOW, PurgeExpiredDataUseCase.BATCH_SIZE);
    }

    private PurgeExpiredDataUseCase useCase(Duration grace, Duration retention) {
        return new PurgeExpiredDataUseCase(repository, clock, grace, retention);
    }
}
