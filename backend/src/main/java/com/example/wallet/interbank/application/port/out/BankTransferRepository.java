package com.example.wallet.interbank.application.port.out;

import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface BankTransferRepository {

    BankTransfer insert(NewBankTransfer transfer);

    Optional<BankTransfer> findByIdempotencyKey(UUID walletId, String idempotencyKey);

    Optional<BankTransfer> findByIdAndUserId(UUID id, UUID userId);

    List<BankTransfer> findRecent(UUID userId, int limit);

    /**
     * Takes due transfers for this instance: until {@code now + lease} no other one gets them. If this instance dies,
     * they are due again afterwards.
     */
    List<BankTransfer> claimDue(Instant now, Duration lease, int limit);

    void setNextAttempt(UUID id, Instant nextAttemptAt);

    /** Only from PENDING. False: somebody else was faster. */
    boolean finish(UUID id, BankTransfer.Status status, String failureReason, Instant finishedAt);

    /** Makes the transfer due now. Does nothing if it is final or unknown. */
    void wake(UUID id, Instant now);

    Optional<Instant> findOldestPending();

    BigDecimal sumSince(UUID walletId, Instant since);

    Map<UUID, BankTransfer> findByIds(Collection<UUID> ids);

    List<BankTransfer> findCompletedBetween(Instant from, Instant to);

    Map<UUID, TransferNote> findNotes(Collection<UUID> ids);

    /** The debits of all transfers, or the credits of the refunded ones, in id order after {@code afterId}. */
    List<Movement> findMovementsAfter(boolean refunds, UUID afterId, int limit);

    record NewBankTransfer(
            UUID walletId,
            UUID userId,
            String idempotencyKey,
            String requestHash,
            String accountNumber,
            String accountDisplay,
            BigDecimal amount,
            String note) {}
}
