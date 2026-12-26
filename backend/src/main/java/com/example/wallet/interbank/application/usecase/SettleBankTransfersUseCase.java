package com.example.wallet.interbank.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.interbank.application.port.out.OtherBank;
import com.example.wallet.interbank.application.port.out.OtherBank.Answer;
import com.example.wallet.interbank.application.port.out.OtherBank.NoAnswerException;
import com.example.wallet.interbank.application.port.out.OtherBank.Order;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.interbank.domain.model.BankTransfer.Status;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Brings each transfer to an end that both banks agree on (a "saga": several local transactions, and a refund instead
 * of a rollback). It asks the other bank until there is a final answer:
 *
 * <ul>
 *   <li>paid: completed
 *   <li>refused: the money goes back into the wallet
 *   <li>no answer, or not decided yet: the same order again later, with longer and longer pauses. The bank knows it by
 *       its id.
 *   <li>still nothing after {@code give-up-after}: from now on it asks the bank to cancel instead. The money only goes
 *       back once the bank has confirmed that it did not and will not pay. A refund after a mere timeout would be paid
 *       twice if the order had arrived.
 * </ul>
 */
@Service
public class SettleBankTransfersUseCase {

    private static final Logger log = LoggerFactory.getLogger(SettleBankTransfersUseCase.class);
    private static final int BATCH = 20;
    /** Longer than any call can take, so nobody else works on the same transfer. */
    private static final Duration LEASE = Duration.ofMinutes(1);

    private static final Duration LONGEST_PAUSE = Duration.ofMinutes(5);

    private final OtherBank otherBank;
    private final BankTransferRepository repository;
    private final WalletAccounts walletAccounts;
    private final LedgerPosting ledgerPosting;
    private final UserDirectory userDirectory;
    private final EmailSender emailSender;
    private final AuditTrail auditTrail;
    private final WalletMetrics walletMetrics;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final Duration giveUpAfter;
    private final Duration firstPause;

    public SettleBankTransfersUseCase(
            OtherBank otherBank,
            BankTransferRepository repository,
            WalletAccounts walletAccounts,
            LedgerPosting ledgerPosting,
            UserDirectory userDirectory,
            EmailSender emailSender,
            AuditTrail auditTrail,
            WalletMetrics walletMetrics,
            TransactionTemplate transactions,
            Clock clock,
            @Value("${wallet.other-bank.give-up-after:PT10M}") Duration giveUpAfter,
            @Value("${wallet.other-bank.first-pause:PT5S}") Duration firstPause) {
        this.otherBank = otherBank;
        this.repository = repository;
        this.walletAccounts = walletAccounts;
        this.ledgerPosting = ledgerPosting;
        this.userDirectory = userDirectory;
        this.emailSender = emailSender;
        this.auditTrail = auditTrail;
        this.walletMetrics = walletMetrics;
        this.transactions = transactions;
        this.clock = clock;
        this.giveUpAfter = giveUpAfter;
        this.firstPause = firstPause;
    }

    /** Works on what is due. Returns how many transfers that were. */
    public int runDue() {
        if (!otherBank.configured()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        List<BankTransfer> due = repository.claimDue(now, LEASE, BATCH);
        // At the same time: one slow answer must not hold up the others.
        try (ExecutorService calls = Executors.newVirtualThreadPerTaskExecutor()) {
            due.forEach(transfer -> calls.submit(() -> settle(transfer)));
        }
        walletMetrics.oldestPendingBankTransfer(repository
                .findOldestPending()
                .map(created -> Duration.between(created, Instant.now(clock)))
                .orElse(Duration.ZERO));
        return due.size();
    }

    /**
     * The other bank says that something has changed. That is only a reason to ask, not an answer: so the call needs no
     * signature, may come twice and in any order, and nobody can fake a payment with it.
     */
    public void wake(UUID id) {
        repository.wake(id, Instant.now(clock));
    }

    private void settle(BankTransfer transfer) {
        try {
            boolean givingUp = Instant.now(clock).isAfter(transfer.createdAt().plus(giveUpAfter));
            Answer answer = givingUp
                    ? otherBank.cancel(transfer.id())
                    : otherBank.send(
                            new Order(transfer.id(), transfer.accountNumber(), transfer.amount(), transfer.note()));
            switch (answer.state()) {
                case COMPLETED -> complete(transfer);
                case REJECTED -> refund(transfer, answer.reason() == null ? "Refused" : answer.reason());
                case CANCELLED -> refund(transfer, "The other bank did not answer in time");
                default -> askAgainLater(transfer, answer.state().name());
            }
        } catch (NoAnswerException ex) {
            askAgainLater(transfer, ex.getMessage());
        } catch (RuntimeException ex) {
            // The lease runs out, and then somebody tries again.
            log.error("Bank transfer {} could not be worked on", transfer.id(), ex);
        }
    }

    private void askAgainLater(BankTransfer transfer, String why) {
        Duration pause = firstPause.multipliedBy(1L << Math.min(transfer.attempts() - 1, 10));
        if (pause.compareTo(LONGEST_PAUSE) > 0) {
            pause = LONGEST_PAUSE;
        }
        log.info("Bank transfer {} is still open after {} attempts: {}", transfer.id(), transfer.attempts(), why);
        repository.setNextAttempt(transfer.id(), Instant.now(clock).plus(pause));
    }

    private void complete(BankTransfer transfer) {
        transactions.executeWithoutResult(tx -> {
            if (repository.finish(transfer.id(), Status.COMPLETED, null, Instant.now(clock))) {
                record(transfer, "BANK_TRANSFER_COMPLETED");
                walletMetrics.bankTransferFinished(Status.COMPLETED.name());
            }
        });
    }

    private void refund(BankTransfer transfer, String reason) {
        transactions.executeWithoutResult(tx -> {
            // Also if the wallet is frozen by now: the money belongs to its owner.
            Wallet wallet = walletAccounts.lock(transfer.walletId()).orElseThrow();
            String shortReason = reason.substring(0, Math.min(reason.length(), 255));
            if (repository.finish(transfer.id(), Status.REFUNDED, shortReason, Instant.now(clock))) {
                ledgerPosting.postBankRefund(wallet, transfer.amount(), transfer.id());
                record(transfer, "BANK_TRANSFER_REFUNDED");
                userDirectory
                        .findById(transfer.userId())
                        .ifPresent(user -> emailSender.send(
                                user.id(),
                                user.email(),
                                "Your transfer was returned",
                                "Your transfer of " + transfer.amount().toPlainString() + " THB to "
                                        + transfer.accountDisplay()
                                        + " could not be completed. The money is back in your wallet."));
                walletMetrics.bankTransferFinished(Status.REFUNDED.name());
            }
        });
    }

    private void record(BankTransfer transfer, String action) {
        auditTrail.record(new AuditLog(
                transfer.userId(),
                action,
                "BANK_TRANSFER",
                transfer.id(),
                "bank-" + transfer.id(),
                "{\"amount\":\"" + transfer.amount().toPlainString() + "\",\"attempts\":" + transfer.attempts() + "}"));
    }
}
