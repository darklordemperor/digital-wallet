package com.example.wallet.ledger.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletStatusControl;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin action: freeze or unfreeze a wallet. Frozen wallets reject top-ups and transfers in or out. */
@Service
public class ChangeWalletStatusUseCase implements WalletStatusControl {

    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "FROZEN");

    private final WalletRepository walletRepository;
    private final AuditLogRepository auditLogRepository;

    public ChangeWalletStatusUseCase(WalletRepository walletRepository, AuditLogRepository auditLogRepository) {
        this.walletRepository = walletRepository;
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Sets the wallet status. Idempotent: asking for the current status changes nothing and writes no audit row.
     * Locks the wallet row so the change serializes with in-flight top-ups and transfers.
     */
    @Override
    @Transactional
    public Wallet changeStatus(UUID adminUserId, UUID walletId, String rawStatus, String reason, String requestId) {
        String status = rawStatus == null ? "" : rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(status)) {
            throw new InvalidInputException("Unsupported wallet status: " + rawStatus);
        }
        Wallet wallet = walletRepository
                .findByIdForUpdate(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        if (wallet.userId().equals(adminUserId)) {
            throw new InvalidInputException("Admin cannot change status of their own account.");
        }
        if (wallet.status().equals(status)) {
            return wallet;
        }

        Wallet updated = walletRepository.updateStatus(walletId, status);
        String action = "FROZEN".equals(status) ? "WALLET_FROZEN" : "WALLET_UNFROZEN";
        String metadataJson = "{\"from\":\"" + wallet.status() + "\",\"to\":\"" + status + "\",\"reason\":\""
                + escapeJson(reason) + "\"}";
        auditLogRepository.insert(new AuditLog(adminUserId, action, "WALLET", walletId, requestId, metadataJson));
        return updated;
    }

    private static String escapeJson(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
