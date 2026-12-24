package com.example.wallet.risk.application.port.out;

import com.example.wallet.risk.api.RiskAlert;
import com.example.wallet.shared.domain.model.PagedResult;
import java.util.Optional;
import java.util.UUID;

/** The alerts it returns have no {@code userEmail}: that belongs to another module. */
public interface RiskAlertRepository {

    void insert(UUID userId, UUID walletId, UUID transferId, String ruleCode, String severity, String summary);

    Optional<RiskAlert> findById(UUID id);

    RiskAlert resolve(UUID id, String status, UUID resolvedBy);

    PagedResult<RiskAlert> findByStatus(String status, int page, int size);
}
