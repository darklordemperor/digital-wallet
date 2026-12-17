package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.Transfer;
import java.math.BigDecimal;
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
            String note);
}
