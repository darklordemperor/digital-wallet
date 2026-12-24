package com.example.wallet.transfer.application.port.out;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.transfer.domain.model.Transfer;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository {

    Optional<Transfer> findByFromWalletIdAndIdempotencyKey(UUID fromWalletId, String idempotencyKey);

    Transfer insert(
            UUID fromWalletId,
            UUID toWalletId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String note,
            String recipientDisplay,
            RecipientRef recipientRef);

    Optional<Transfer> findById(UUID transferId);

    /** COMPLETED to REVERSED; no-op for any other status. */
    void markReversed(UUID transferId);

    /** Sum of completed (not reversed) transfers sent by the wallet at or after {@code since}; zero when none. */
    BigDecimal sumOutgoingSince(UUID fromWalletId, Instant since);

    /** Transfers sent in {@code [from, to]}, both inclusive. */
    long countSentBetween(UUID fromWalletId, Instant from, Instant to);

    /** For reconciliation: rows in id order after {@code afterId}; null starts from the first one. */
    List<Movement> findMovementsAfter(UUID afterId, int limit);

    /** The transfers with these ids; unknown ids are left out. */
    Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds);
}
