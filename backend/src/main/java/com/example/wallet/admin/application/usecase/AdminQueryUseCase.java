package com.example.wallet.admin.application.usecase;

import com.example.wallet.admin.application.port.out.AdminQueryRepository;
import com.example.wallet.admin.domain.model.AdminTransactionView;
import com.example.wallet.admin.domain.model.AdminWalletView;
import com.example.wallet.admin.domain.model.AuditLogView;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.model.PagedResult;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminQueryUseCase {

    private final AdminQueryRepository adminQueryRepository;

    public AdminQueryUseCase(AdminQueryRepository adminQueryRepository) {
        this.adminQueryRepository = adminQueryRepository;
    }

    @Transactional(readOnly = true)
    public PagedResult<AdminWalletView> listWallets(String email, String status, int page, int size) {
        String normalizedStatus = blankToNull(status);
        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase(Locale.ROOT);
            if (!normalizedStatus.equals("ACTIVE") && !normalizedStatus.equals("FROZEN")) {
                throw new InvalidInputException("Unsupported wallet status: " + status);
            }
        }
        String normalizedEmail = blankToNull(email);
        return adminQueryRepository.findWallets(
                normalizedEmail == null ? null : normalizedEmail.toLowerCase(Locale.ROOT),
                normalizedStatus,
                page,
                size);
    }

    @Transactional(readOnly = true)
    public PagedResult<AuditLogView> listAuditLogs(
            String action, UUID entityId, Instant from, Instant to, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInputException("'from' must not be after 'to'");
        }
        String normalizedAction = blankToNull(action);
        return adminQueryRepository.findAuditLogs(
                normalizedAction == null ? null : normalizedAction.toUpperCase(Locale.ROOT),
                entityId,
                from,
                to,
                page,
                size);
    }

    @Transactional(readOnly = true)
    public PagedResult<AdminTransactionView> listTransactions(String email, String type, int page, int size) {
        String normalizedEmail = blankToNull(email);
        String normalizedType = blankToNull(type);
        return adminQueryRepository.findTransactions(
                normalizedEmail == null ? null : normalizedEmail.toLowerCase(Locale.ROOT),
                normalizedType == null ? null : normalizedType.toUpperCase(Locale.ROOT),
                page,
                size);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
