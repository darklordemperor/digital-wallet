package com.example.wallet.transfer.application.port.out;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.transfer.api.TransferReversal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferReversalRepository {

    Optional<TransferReversal> findByIdempotencyKey(UUID adminUserId, String idempotencyKey);

    Optional<TransferReversal> findByTransferId(UUID transferId);

    TransferReversal insert(
            UUID transferId,
            UUID adminUserId,
            String idempotencyKey,
            String requestHash,
            BigDecimal amount,
            String reason);

    /** For reconciliation: rows in id order after {@code afterId}; null starts from the first one. */
    List<Movement> findMovementsAfter(UUID afterId, int limit);

    /** Transfers whose {@code REVERSED} status disagrees with the existence of a reversal. */
    long countStatusMismatches();
}
