package com.example.wallet.interbank.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.interbank.application.port.out.OtherBank;
import com.example.wallet.interbank.application.port.out.OtherBank.Answer;
import com.example.wallet.interbank.application.port.out.OtherBank.NoAnswerException;
import com.example.wallet.interbank.application.port.out.OtherBank.Order;
import com.example.wallet.interbank.application.port.out.OtherBank.State;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.interbank.domain.model.BankTransfer.Status;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/** When does the money go back? Only after the other bank has said that it did not pay and will not. */
class SettleBankTransfersUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");
    private static final Duration GIVE_UP_AFTER = Duration.ofMinutes(10);
    private static final UUID ID = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final BigDecimal AMOUNT = new BigDecimal("100.00");
    private static final Wallet WALLET =
            new Wallet(UUID.randomUUID(), USER, BigDecimal.ZERO, "THB", "FROZEN", NOW, NOW);

    private final OtherBank otherBank = mock(OtherBank.class);
    private final BankTransferRepository repository = mock(BankTransferRepository.class);
    private final WalletAccounts wallets = mock(WalletAccounts.class);
    private final LedgerPosting ledger = mock(LedgerPosting.class);
    private final UserDirectory users = mock(UserDirectory.class);
    private final EmailSender emails = mock(EmailSender.class);
    private final AuditTrail audit = mock(AuditTrail.class);
    private final WalletMetrics metrics = mock(WalletMetrics.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final SettleBankTransfersUseCase useCase = new SettleBankTransfersUseCase(
            otherBank,
            repository,
            wallets,
            ledger,
            users,
            emails,
            audit,
            metrics,
            transactions,
            Clock.fixed(NOW, ZoneOffset.UTC),
            GIVE_UP_AFTER,
            Duration.ofSeconds(5));

    @BeforeEach
    void setUp() {
        given(otherBank.configured()).willReturn(true);
        given(wallets.lock(WALLET.id())).willReturn(Optional.of(WALLET));
        given(repository.finish(eq(ID), any(), any(), any())).willReturn(true);
        given(repository.findOldestPending()).willReturn(Optional.empty());
        doAnswer(call -> {
                    Consumer<TransactionStatus> work = call.getArgument(0);
                    work.accept(mock(TransactionStatus.class));
                    return null;
                })
                .when(transactions)
                .executeWithoutResult(any());
    }

    @Test
    void paidMeansCompletedAndNoMoneyGoesBack() {
        due(Duration.ZERO, 1);
        given(otherBank.send(new Order(ID, "1234567890", AMOUNT, "Rent")))
                .willReturn(new Answer(State.COMPLETED, null));

        assertThat(useCase.runDue()).isEqualTo(1);

        then(repository).should().finish(ID, Status.COMPLETED, null, NOW);
        then(ledger).shouldHaveNoInteractions();
        then(metrics).should().bankTransferFinished("COMPLETED");
        assertThat(audited()).isEqualTo("BANK_TRANSFER_COMPLETED");
    }

    @Test
    void refusedMeansThatTheMoneyGoesBackAndTheUserIsTold() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.REJECTED, "Account closed"));

        given(users.findById(USER)).willReturn(Optional.of(new UserAccount(USER, "alice@example.com", "Alice")));

        useCase.runDue();

        then(repository).should().finish(ID, Status.REFUNDED, "Account closed", NOW);
        then(ledger).should().postBankRefund(WALLET, AMOUNT, ID);
        then(emails).should().send(eq(USER), eq("alice@example.com"), anyString(), contains("100.00 THB"));
        then(metrics).should().bankTransferFinished("REFUNDED");
        assertThat(audited()).isEqualTo("BANK_TRANSFER_REFUNDED");
    }

    @Test
    void refusedWithoutAReasonStillHasOne() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.REJECTED, null));

        useCase.runDue();

        then(repository).should().finish(ID, Status.REFUNDED, "Refused", NOW);
    }

    @Test
    void neverRefundsTwiceWhenSomebodyElseWasFaster() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.REJECTED, "x".repeat(300)));
        given(repository.finish(ID, Status.REFUNDED, "x".repeat(255), NOW)).willReturn(false);

        useCase.runDue();

        then(repository).should().finish(ID, Status.REFUNDED, "x".repeat(255), NOW);
        then(ledger).shouldHaveNoInteractions();
        then(emails).shouldHaveNoInteractions();
        then(metrics).should(never()).bankTransferFinished(any());
    }

    @Test
    void doesNotCountACompletionTwice() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.COMPLETED, null));
        given(repository.finish(ID, Status.COMPLETED, null, NOW)).willReturn(false);

        useCase.runDue();

        then(audit).shouldHaveNoInteractions();
        then(metrics).should(never()).bankTransferFinished(any());
    }

    @ParameterizedTest
    @CsvSource({"1,PT5S", "2,PT10S", "3,PT20S", "6,PT2M40S", "7,PT5M", "500,PT5M"})
    void silenceIsNotARefusalSoItAsksAgainWithLongerPauses(int attempts, Duration pause) {
        due(GIVE_UP_AFTER, attempts);
        given(otherBank.send(any())).willThrow(new NoAnswerException("timeout", null));

        useCase.runDue();

        then(repository).should().setNextAttempt(ID, NOW.plus(pause));
        then(otherBank).should(never()).cancel(any());
        nothingEnded();
    }

    @Test
    void undecidedMeansAskAgain() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.PROCESSING, null));

        useCase.runDue();

        then(repository).should().setNextAttempt(ID, NOW.plusSeconds(5));
        nothingEnded();
    }

    @Test
    void afterTheLimitItCancelsAndRefundsOnceThatIsConfirmed() {
        due(GIVE_UP_AFTER.plusMillis(1), 9);
        given(otherBank.cancel(ID)).willReturn(new Answer(State.CANCELLED, null));

        useCase.runDue();

        then(otherBank).should(never()).send(any());
        then(ledger).should().postBankRefund(WALLET, AMOUNT, ID);
    }

    @Test
    void afterTheLimitAPaymentThatDidArriveIsNotRefunded() {
        due(GIVE_UP_AFTER.plusMillis(1), 9);
        given(otherBank.cancel(ID)).willReturn(new Answer(State.COMPLETED, null));

        useCase.runDue();

        then(repository).should().finish(ID, Status.COMPLETED, null, NOW);
        then(ledger).shouldHaveNoInteractions();
    }

    @Test
    void afterTheLimitSilenceStillRefundsNothing() {
        due(Duration.ofDays(3), 500);
        given(otherBank.cancel(ID)).willThrow(new NoAnswerException("connection refused", null));

        useCase.runDue();

        then(repository).should().setNextAttempt(ID, NOW.plus(Duration.ofMinutes(5)));
        nothingEnded();
    }

    @Test
    void anUnexpectedErrorLeavesTheTransferToTheNextAttempt() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willThrow(new IllegalStateException("bug"));

        assertThat(useCase.runDue()).isEqualTo(1);

        nothingEnded();
    }

    @Test
    void reportsTheAgeOfTheOldestOpenTransfer() {
        due(Duration.ZERO, 1);
        given(otherBank.send(any())).willReturn(new Answer(State.PROCESSING, null));
        given(repository.findOldestPending()).willReturn(Optional.of(NOW.minusSeconds(90)));

        useCase.runDue();

        then(metrics).should().oldestPendingBankTransfer(Duration.ofSeconds(90));
    }

    @Test
    void doesNothingWithoutAnotherBank() {
        given(otherBank.configured()).willReturn(false);

        assertThat(useCase.runDue()).isZero();

        then(repository).shouldHaveNoInteractions();
    }

    @Test
    void aHintFromTheOtherBankOnlyMakesTheTransferDue() {
        useCase.wake(ID);

        then(repository).should().wake(ID, NOW);
        then(repository).shouldHaveNoMoreInteractions();
        then(otherBank).shouldHaveNoInteractions();
    }

    private void due(Duration age, int attempts) {
        BankTransfer transfer = new BankTransfer(
                ID,
                WALLET.id(),
                USER,
                "hash",
                "1234567890",
                "Other Bank xxx-x-x6789-x",
                AMOUNT,
                "Rent",
                Status.PENDING,
                null,
                attempts,
                NOW.minus(age),
                null);
        given(repository.claimDue(eq(NOW), any(), anyInt())).willReturn(List.of(transfer));
    }

    private void nothingEnded() {
        then(repository).should(never()).finish(any(), any(), any(), any());
        then(ledger).shouldHaveNoInteractions();
    }

    private String audited() {
        ArgumentCaptor<AuditLog> entry = ArgumentCaptor.forClass(AuditLog.class);
        then(audit).should().record(entry.capture());
        return entry.getValue().action();
    }
}
