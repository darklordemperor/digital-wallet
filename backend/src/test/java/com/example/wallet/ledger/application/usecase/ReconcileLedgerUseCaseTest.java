package com.example.wallet.ledger.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository.MovementCheck;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReconcileLedgerUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-22T00:00:00Z");
    private static final int PAGE = 1_000;

    private final ReconciliationRepository repository = mock(ReconciliationRepository.class);
    private final MovementSource source = mock(MovementSource.class);
    private final WalletMetrics metrics = mock(WalletMetrics.class);
    private final ReconcileLedgerUseCase useCase =
            new ReconcileLedgerUseCase(repository, List.of(source), metrics, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        given(source.checkName()).willReturn("TOPUP_CREDITS");
        given(source.referenceType()).willReturn("TOPUP");
        given(repository.sumWalletBalances()).willReturn(new BigDecimal("0.00"));
    }

    @Test
    void readsEveryPageAndAddsUpMoneyThatEnteredTheSystem() {
        List<Movement> first = movements(PAGE, true);
        List<Movement> second = movements(3, true);
        given(source.findAfter(isNull(), anyInt())).willReturn(first);
        given(source.findAfter(eq(first.getLast().id()), anyInt())).willReturn(second);
        given(repository.check("TOPUP", first)).willReturn(new MovementCheck(PAGE, 0));
        given(repository.check("TOPUP", second)).willReturn(new MovementCheck(3, 0));
        given(repository.countReferences("TOPUP")).willReturn(PAGE + 3L);
        given(repository.sumWalletBalances()).willReturn(new BigDecimal("1003.00"));

        ReconciliationReport report = useCase.run();

        assertThat(report.totalTopups()).isEqualByComparingTo("1003.00");
        assertThat(report.consistent()).isTrue();
        then(metrics).should().reconciliationCompleted(0, 0, NOW);
    }

    @Test
    void addsUnbalancedMovementsOrphanEntriesAndTheSourcesOwnViolations() {
        List<Movement> page = movements(5, false);
        given(source.findAfter(isNull(), anyInt())).willReturn(page);
        given(source.countOwnViolations()).willReturn(10L);
        // Of 5 movements, 4 are in the ledger and 2 are wrong (one of those is the missing one).
        given(repository.check("TOPUP", page)).willReturn(new MovementCheck(4, 2));
        // The ledger knows 7 references, so 3 belong to no movement.
        given(repository.countReferences("TOPUP")).willReturn(7L);

        ReconciliationReport report = useCase.run();

        assertThat(report.invariants())
                .extracting(ReconciliationReport.InvariantCheck::name, ReconciliationReport.InvariantCheck::violations)
                .containsExactly(tuple("TOPUP_CREDITS", 15L), tuple("SYSTEM_TOTAL", 0L));
        // Transfers move money inside the system, so they add nothing to the total.
        assertThat(report.totalTopups()).isEqualByComparingTo("0.00");
        then(metrics).should().reconciliationCompleted(eq(0L), eq(15L), any());
    }

    @Test
    void reportsBalancesThatDoNotAddUpToTheMoneyThatEntered() {
        given(source.findAfter(isNull(), anyInt())).willReturn(List.of());
        given(repository.sumWalletBalances()).willReturn(new BigDecimal("0.01"));

        ReconciliationReport report = useCase.run();

        assertThat(report.consistent()).isFalse();
        assertThat(report.invariants().getLast().violations()).isEqualTo(1);
        then(repository).should(never()).check(any(), anyList());
        then(metrics).should().reconciliationCompleted(anyLong(), eq(1L), any());
    }

    private static List<Movement> movements(int count, boolean fromOutside) {
        return IntStream.range(0, count)
                .mapToObj(i -> new Movement(
                        UUID.randomUUID(),
                        new BigDecimal("1.00"),
                        fromOutside ? null : UUID.randomUUID(),
                        UUID.randomUUID()))
                .toList();
    }
}
