package com.example.wallet.reporting.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.application.usecase.GetTransactionHistoryUseCase;
import com.example.wallet.ledger.domain.model.TransactionItem;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.notification.application.port.out.NotificationRepository;
import com.example.wallet.reporting.application.port.out.MonthlyStatementRepository;
import com.example.wallet.reporting.application.port.out.MonthlySummaryRepository;
import com.example.wallet.reporting.domain.model.MonthlyStatement;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.reporting.domain.model.StatementDraft;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Clock;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Monthly statements: the batch job's read side ({@link #prepare}) and write side ({@link #store}), and the
 * owner-only download. Totals come from the ledger with the same Bangkok month as the monthly summary.
 */
@Service
public class MonthlyStatementService {

    static final String NOTIFICATION_TYPE = "STATEMENT_READY";

    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final MonthlySummaryRepository summaryRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final MonthlyStatementRepository statementRepository;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

    public MonthlyStatementService(
            WalletRepository walletRepository,
            UserRepository userRepository,
            MonthlySummaryRepository summaryRepository,
            LedgerEntryRepository ledgerEntryRepository,
            MonthlyStatementRepository statementRepository,
            NotificationRepository notificationRepository,
            Clock clock) {
        this.walletRepository = walletRepository;
        this.userRepository = userRepository;
        this.summaryRepository = summaryRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.statementRepository = statementRepository;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    /**
     * Data for one wallet's statement, or empty when it already has one for the month (restart) or had no
     * ledger entries in it (no empty statements, no notification).
     */
    @Transactional(readOnly = true)
    public Optional<StatementDraft> prepare(UUID walletId, BangkokMonth month) {
        if (statementRepository.exists(walletId, month.month())) {
            return Optional.empty();
        }
        MonthlySummary summary = summaryRepository.summarize(walletId, month, clock.instant());
        if (summary.entryCount() == 0) {
            return Optional.empty();
        }
        Wallet wallet = walletRepository.findById(walletId).orElseThrow();
        User owner = userRepository.findById(wallet.userId()).orElseThrow();
        List<TransactionItem> items = new ArrayList<>();
        // The ledger query's upper bound is inclusive; stop one microsecond before the next month.
        ledgerEntryRepository.streamTransactions(
                walletId,
                month.start(),
                month.endExclusive().minus(1, ChronoUnit.MICROS),
                null,
                GetTransactionHistoryUseCase.MAX_EXPORT_ROWS,
                items::add);
        return Optional.of(new StatementDraft(walletId, owner.id(), owner.email(), summary, items));
    }

    /**
     * Writes one chunk of statements and their "statement ready" notifications in one transaction (the
     * batch chunk's). Both are idempotent per wallet+month, so a restarted chunk creates no duplicates.
     */
    @Transactional
    public int store(List<MonthlyStatement> statements) {
        int written = 0;
        for (MonthlyStatement statement : statements) {
            if (statementRepository.insertIfAbsent(statement)) {
                written++;
                notificationRepository.insertIfAbsent(
                        statement.userId(),
                        NOTIFICATION_TYPE,
                        "Your " + statement.month() + " statement is ready",
                        "Download it from the History page.",
                        statementReference(statement.walletId(), statement.month()));
            }
        }
        return written;
    }

    @Transactional(readOnly = true)
    public List<MonthlyStatement> listMine(UUID userId) {
        return statementRepository.listByUser(userId);
    }

    /** Owner only: the user id comes from the JWT, so another user's statement can never be addressed. */
    @Transactional(readOnly = true)
    public MonthlyStatement downloadMine(UUID userId, YearMonth month) {
        return statementRepository
                .findByUserAndMonth(userId, month)
                .orElseThrow(() -> new ResourceNotFoundException("STATEMENT_NOT_FOUND", "Statement not found."));
    }

    /** Stable id per wallet and month, the notification's dedup key. */
    static UUID statementReference(UUID walletId, YearMonth month) {
        return UUID.nameUUIDFromBytes(
                ("statement:" + walletId + ":" + month).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
