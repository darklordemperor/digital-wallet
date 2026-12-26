package com.example.wallet.interbank.application.usecase;

import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.interbank.application.port.out.OtherBank;
import com.example.wallet.interbank.application.port.out.OtherBank.Payment;
import com.example.wallet.interbank.domain.exception.BankTransfersUnavailableException;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.interbank.domain.model.BankTransfer.Status;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Compares our transfers with the list of the other bank. Every step before may be right on its own and the two sides
 * still differ, because of a bug on either side or a restored backup. Like the check of the ledger, it only reports.
 */
@Service
public class ReconcileOtherBankUseCase {

    /** The two sides finish the same transfer at different times, so each looks a bit further on the other side. */
    private static final Duration MARGIN = Duration.ofDays(1);

    private static final Logger log = LoggerFactory.getLogger(ReconcileOtherBankUseCase.class);

    private final OtherBank otherBank;
    private final BankTransferRepository repository;
    private final WalletMetrics walletMetrics;
    private final Clock clock;

    public ReconcileOtherBankUseCase(
            OtherBank otherBank, BankTransferRepository repository, WalletMetrics walletMetrics, Clock clock) {
        this.otherBank = otherBank;
        this.repository = repository;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    public enum Kind {
        /** The other bank paid something that we never sent. */
        UNKNOWN_HERE,
        /** The other bank paid, and we gave the money back or still wait. */
        NOT_COMPLETED_HERE,
        /** We think it was paid, and the other bank has no such payment. */
        MISSING_THERE,
        AMOUNT_DIFFERS
    }

    public record Difference(Kind kind, UUID id, BigDecimal ourAmount, BigDecimal theirAmount) {}

    public record Report(
            Instant from,
            Instant to,
            int ours,
            int theirs,
            BigDecimal ourTotal,
            BigDecimal theirTotal,
            List<Difference> differences) {

        public Report {
            differences = List.copyOf(differences);
        }
    }

    public Report run(Instant from, Instant to) {
        if (!otherBank.configured()) {
            throw new BankTransfersUnavailableException();
        }
        List<Payment> wide = otherBank.payments(from.minus(MARGIN), to.plus(MARGIN));
        List<Payment> theirs = wide.stream()
                .filter(payment -> !payment.completedAt().isBefore(from)
                        && payment.completedAt().isBefore(to))
                .toList();
        List<BankTransfer> ours = repository.findCompletedBetween(from, to);
        Map<UUID, BankTransfer> known =
                repository.findByIds(theirs.stream().map(Payment::id).toList());
        Set<UUID> paidThere = wide.stream().map(Payment::id).collect(Collectors.toSet());

        List<Difference> differences = new ArrayList<>();
        for (Payment payment : theirs) {
            BankTransfer transfer = known.get(payment.id());
            BigDecimal ourAmount = transfer == null ? null : transfer.amount();
            if (transfer == null) {
                differences.add(new Difference(Kind.UNKNOWN_HERE, payment.id(), null, payment.amount()));
            } else if (transfer.status() != Status.COMPLETED) {
                differences.add(new Difference(Kind.NOT_COMPLETED_HERE, payment.id(), ourAmount, payment.amount()));
            } else if (ourAmount.compareTo(payment.amount()) != 0) {
                differences.add(new Difference(Kind.AMOUNT_DIFFERS, payment.id(), ourAmount, payment.amount()));
            }
        }
        ours.stream()
                .filter(transfer -> !paidThere.contains(transfer.id()))
                .map(transfer -> new Difference(Kind.MISSING_THERE, transfer.id(), transfer.amount(), null))
                .forEach(differences::add);

        if (differences.isEmpty()) {
            log.info("Other bank reconciliation OK: {} payments from {} to {}", theirs.size(), from, to);
        } else {
            log.error("Other bank reconciliation from {} to {} found differences: {}", from, to, differences);
        }
        walletMetrics.otherBankReconciled(differences.size(), Instant.now(clock));
        return new Report(
                from,
                to,
                ours.size(),
                theirs.size(),
                sum(ours.stream().map(BankTransfer::amount).toList()),
                sum(theirs.stream().map(Payment::amount).toList()),
                differences);
    }

    private static BigDecimal sum(List<BigDecimal> amounts) {
        return amounts.stream().reduce(new BigDecimal("0.00"), BigDecimal::add);
    }
}
