package com.example.wallet.transfer.application.port.out;

import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.transfer.domain.model.Transfer;
import java.math.BigDecimal;
import java.time.Instant;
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
}
