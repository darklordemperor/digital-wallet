package com.example.wallet.risk.api;

import com.example.wallet.shared.domain.model.PagedResult;
import java.util.UUID;

/** Reviews fraud and velocity alerts on behalf of an admin. */
public interface RiskAlerts {

    /** A null or blank {@code status} returns every alert. */
    PagedResult<RiskAlert> list(String status, int page, int size);

    /** Closes an open alert without action. An alert that is already closed stays as it is. */
    RiskAlert dismiss(UUID adminUserId, UUID alertId, String requestId);

    /** Freezes the flagged wallet and marks the alert as actioned, in one transaction. */
    RiskAlert freezeFromAlert(UUID adminUserId, UUID alertId, String requestId);
}
