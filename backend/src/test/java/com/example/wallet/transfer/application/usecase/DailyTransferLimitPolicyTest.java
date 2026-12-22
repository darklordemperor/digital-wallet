package com.example.wallet.transfer.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.shared.domain.exception.DomainException;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import com.example.wallet.transfer.domain.exception.DailyTransferLimitExceededException;
import com.example.wallet.transfer.domain.model.DailyLimitStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DailyTransferLimitPolicyTest {

    // 2026-12-19 01:30 in Bangkok (UTC+7) is still 2026-12-18 in UTC: the business day must follow Bangkok.
    private static final Instant NOW = Instant.parse("2026-12-18T18:30:00Z");
    private static final Instant BANGKOK_DAY_START = Instant.parse("2026-12-18T17:00:00Z");
    private static final Instant BANGKOK_NEXT_DAY = Instant.parse("2026-12-19T17:00:00Z");
    private static final UUID WALLET_ID = UUID.randomUUID();

    private final TransferRepository transferRepository = mock(TransferRepository.class);
    private final WalletRepository walletRepository = mock(WalletRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void statusShouldUseDefaultLimitAndBangkokDayBoundaries() {
        given(walletRepository.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.empty());
        given(transferRepository.sumOutgoingSince(WALLET_ID, BANGKOK_DAY_START)).willReturn(new BigDecimal("1200"));

        DailyLimitStatus status = policy("5000.00").status(WALLET_ID);

        assertThat(status.dailyLimit()).isEqualByComparingTo("5000.00");
        assertThat(status.customLimit()).isFalse();
        assertThat(status.usedToday()).isEqualTo(new BigDecimal("1200.00"));
        assertThat(status.remainingToday()).isEqualTo(new BigDecimal("3800.00"));
        assertThat(status.resetsAt()).isEqualTo(BANGKOK_NEXT_DAY);
    }

    @Test
    void customLimitShouldOverrideDefaultAndRemainingNeverGoesNegative() {
        given(walletRepository.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.of(new BigDecimal("1000.00")));
        given(transferRepository.sumOutgoingSince(eq(WALLET_ID), any())).willReturn(new BigDecimal("1500.00"));

        DailyLimitStatus status = policy("5000.00").status(WALLET_ID);

        assertThat(status.customLimit()).isTrue();
        assertThat(status.dailyLimit()).isEqualByComparingTo("1000.00");
        assertThat(status.remainingToday()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void checkShouldAllowExactlyTheRemainingAmount() {
        given(walletRepository.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.empty());
        given(transferRepository.sumOutgoingSince(eq(WALLET_ID), any())).willReturn(new BigDecimal("4000.00"));
        DailyTransferLimitPolicy policy = policy("5000.00");

        assertThatCode(() -> policy.check(WALLET_ID, new BigDecimal("1000.00"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.check(WALLET_ID, new BigDecimal("1000.01")))
                .isInstanceOf(DailyTransferLimitExceededException.class)
                .extracting(ex -> ((DomainException) ex).getCode())
                .isEqualTo("DAILY_LIMIT_EXCEEDED");
    }

    @Test
    void nonPositiveDefaultLimitShouldFailFast() {
        assertThatThrownBy(() -> policy("0.00"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("daily-limit");
    }

    private DailyTransferLimitPolicy policy(String defaultLimit) {
        return new DailyTransferLimitPolicy(
                transferRepository, walletRepository, clock, new BigDecimal(defaultLimit), "Asia/Bangkok");
    }
}
