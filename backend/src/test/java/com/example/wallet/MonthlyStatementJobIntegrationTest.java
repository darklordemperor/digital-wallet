package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.LedgerTotals;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.reporting.adapter.in.batch.StatementJobRunner;
import com.example.wallet.reporting.application.usecase.MonthlyStatementService;
import com.example.wallet.reporting.domain.model.MonthlyStatement;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Spring Batch statements: failure mid-job, restart from checkpoint, no duplicates, owner-only download. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MonthlyStatementJobIntegrationTest {

    @Autowired
    private StatementJobRunner runner;

    @Autowired
    private MonthlyStatementService service;

    @MockitoSpyBean
    private LedgerTotals ledgerTotals;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private Clock clock;

    @Test
    void failedRunShouldResumeAndProduceExactlyOneStatementAndNotificationPerActiveWallet() {
        BangkokMonth month = BangkokMonth.previous(clock);
        User alice = newUser("stmt-alice");
        User bob = newUser("stmt-bob");
        User idle = newUser("stmt-idle");
        topupInMonth(alice, "120.00", month);
        topupInMonth(bob, "80.00", month);
        topupUseCase.execute(idle.id(), "stmt-" + UUID.randomUUID(), new BigDecimal("5.00"), "req"); // this month
        Wallet bobWallet = walletRepository.findByUserId(bob.id()).orElseThrow();

        // Simulate a crash while processing Bob's wallet in the first run only.
        AtomicBoolean failOnce = new AtomicBoolean(true);
        doAnswer(invocation -> {
                    if (failOnce.getAndSet(false)) {
                        throw new IllegalStateException("simulated crash");
                    }
                    return invocation.callRealMethod();
                })
                .when(ledgerTotals)
                .between(eq(bobWallet.id()), any(), any());

        JobExecution failed = runner.run(month.month());
        assertThat(failed.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(failed.getExitStatus().getExitDescription()).contains("simulated crash");

        JobExecution resumed = runner.run(month.month());
        assertThat(resumed.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(resumed.getJobInstance().getInstanceId())
                .isEqualTo(failed.getJobInstance().getInstanceId());

        // Running a completed month again changes nothing.
        JobExecution again = runner.run(month.month());
        assertThat(again.getId()).isEqualTo(resumed.getId());

        MonthlyStatement aliceStatement = service.downloadMine(alice.id(), month.month());
        assertThat(aliceStatement.totalIn()).isEqualByComparingTo("120.00");
        assertThat(aliceStatement.entryCount()).isEqualTo(1);
        assertThat(new String(aliceStatement.pdf(), 0, 5, StandardCharsets.US_ASCII))
                .isEqualTo("%PDF-");
        assertThat(service.downloadMine(bob.id(), month.month()).totalIn()).isEqualByComparingTo("80.00");

        assertThat(countRows("reporting.monthly_statements", alice)).isEqualTo(1);
        assertThat(countRows("reporting.monthly_statements", bob)).isEqualTo(1);
        assertThat(countNotifications(alice)).isEqualTo(1);
        assertThat(countNotifications(bob)).isEqualTo(1);
        // No ledger entries that month: no statement, no notification.
        assertThat(countRows("reporting.monthly_statements", idle)).isZero();
        assertThat(countNotifications(idle)).isZero();

        // Owner only: another user cannot read Alice's month.
        assertThatThrownBy(() -> service.downloadMine(idle.id(), month.month()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void currentMonthShouldBeRejected() {
        assertThatThrownBy(() -> runner.run(YearMonth.now(clock.withZone(BangkokMonth.ZONE))))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void monthBoundariesShouldFollowBangkokTimeAcrossTheYearEnd() {
        BangkokMonth december = new BangkokMonth(YearMonth.of(2025, 12));
        // 2026-01-01 00:00 in Bangkok is 2025-12-31 17:00 UTC.
        assertThat(december.endExclusive())
                .isEqualTo(OffsetDateTime.parse("2025-12-31T17:00:00Z").toInstant());
        assertThat(december.start())
                .isEqualTo(OffsetDateTime.parse("2025-11-30T17:00:00Z").toInstant());
    }

    private long countRows(String table, User user) {
        return jdbcClient
                .sql("SELECT count(*) FROM " + table + " WHERE user_id = :id")
                .param("id", user.id())
                .query(Long.class)
                .single();
    }

    private long countNotifications(User user) {
        return jdbcClient
                .sql("SELECT count(*) FROM shared.outbox_events WHERE aggregate_id = :id"
                        + " AND event_type = 'wallet.notification.requested'"
                        + " AND payload ->> 'type' = 'STATEMENT_READY'")
                .param("id", user.id())
                .query(Long.class)
                .single();
    }

    private void topupInMonth(User user, String amount, BangkokMonth month) {
        var result = topupUseCase.execute(user.id(), "stmt-" + UUID.randomUUID(), new BigDecimal(amount), "req");
        jdbcClient
                .sql("UPDATE ledger.ledger_entries SET created_at = :at WHERE reference_type = 'TOPUP'"
                        + " AND reference_id = :id")
                .param("at", OffsetDateTime.ofInstant(month.start().plusSeconds(3_600), ZoneOffset.UTC))
                .param("id", result.topupId())
                .update();
    }

    private User newUser(String prefix) {
        User user = userRepository.insert(prefix + "-" + UUID.randomUUID() + "@example.com", "hash", "Statement");
        walletRepository.insert(user.id());
        return user;
    }
}
