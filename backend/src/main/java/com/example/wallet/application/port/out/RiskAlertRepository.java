package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.PagedResult;
import com.example.wallet.domain.model.RiskAlert;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RiskAlertRepository {

    void insert(UUID userId, UUID walletId, UUID transferId, String ruleCode, String severity, String summary);

    long countRecentTransfers(UUID fromWalletId, Instant since);

    Optional<RiskAlert> findById(UUID id);

    RiskAlert resolve(UUID id, String status, UUID resolvedBy);

    PagedResult<RiskAlert> findByStatus(String status, int page, int size);
}
