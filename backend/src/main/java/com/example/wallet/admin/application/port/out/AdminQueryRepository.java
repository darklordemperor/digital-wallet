package com.example.wallet.admin.application.port.out;

import com.example.wallet.admin.domain.model.AdminTransactionView;
import com.example.wallet.admin.domain.model.AdminWalletView;
import com.example.wallet.admin.domain.model.AuditLogView;
import com.example.wallet.shared.domain.model.PagedResult;
import java.time.Instant;
import java.util.UUID;

/** Read-only queries for the admin console. Null filters are ignored. */
public interface AdminQueryRepository {

    PagedResult<AdminWalletView> findWallets(String emailContains, String status, int page, int size);

    PagedResult<AuditLogView> findAuditLogs(String action, UUID entityId, Instant from, Instant to, int page, int size);

    PagedResult<AdminTransactionView> findTransactions(String emailContains, String entryType, int page, int size);
}
