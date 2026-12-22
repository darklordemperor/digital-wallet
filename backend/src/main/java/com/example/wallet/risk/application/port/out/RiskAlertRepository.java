package com.example.wallet.risk.application.port.out;

import com.example.wallet.risk.domain.model.RiskAlert;
import com.example.wallet.shared.domain.model.PagedResult;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RiskAlertRepository {

    void insert(UUID userId, UUID walletId, UUID transferId, String ruleCode, String severity, String summary);

    /** Outgoing transfers of the wallet created in {@code [from, to]} (both inclusive). */
    long countTransfersBetween(UUID fromWalletId, Instant from, Instant to);

    Optional<RiskAlert> findById(UUID id);

    RiskAlert resolve(UUID id, String status, UUID resolvedBy);

    PagedResult<RiskAlert> findByStatus(String status, int page, int size);
}
