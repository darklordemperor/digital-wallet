package com.example.wallet.payment.application.port.out;

import com.example.wallet.payment.domain.model.Topup;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface TopupRepository {

    Optional<Topup> findByWalletIdAndIdempotencyKey(UUID walletId, String idempotencyKey);

    Topup insert(UUID walletId, String idempotencyKey, String requestHash, BigDecimal amount);
}
