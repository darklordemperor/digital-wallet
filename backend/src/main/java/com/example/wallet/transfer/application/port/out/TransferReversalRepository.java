package com.example.wallet.transfer.application.port.out;

import com.example.wallet.transfer.domain.model.TransferReversal;
import java.math.BigDecimal;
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
}
