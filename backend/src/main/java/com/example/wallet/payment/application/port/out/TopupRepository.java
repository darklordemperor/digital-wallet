package com.example.wallet.payment.application.port.out;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.payment.domain.model.Topup;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TopupRepository {

    Optional<Topup> findByWalletIdAndIdempotencyKey(UUID walletId, String idempotencyKey);

    Topup insert(UUID walletId, String idempotencyKey, String requestHash, BigDecimal amount);

    /** For reconciliation: rows in id order after {@code afterId}; null starts from the first one. */
    List<Movement> findMovementsAfter(UUID afterId, int limit);
}
