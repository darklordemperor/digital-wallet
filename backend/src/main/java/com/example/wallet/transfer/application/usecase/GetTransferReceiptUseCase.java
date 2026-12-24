package com.example.wallet.transfer.application.usecase;

import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import com.example.wallet.transfer.domain.model.TransferReceiptRow;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Receipt for one transfer, visible only to its sender and recipient (404 for anyone else). */
@Service
public class GetTransferReceiptUseCase {

    private final TransferParties transfers;
    private final LedgerPosting ledgerPosting;

    public GetTransferReceiptUseCase(TransferParties transfers, LedgerPosting ledgerPosting) {
        this.transfers = transfers;
        this.ledgerPosting = ledgerPosting;
    }

    public enum Role {
        SENDER,
        RECIPIENT
    }

    /**
     * @param recipientDisplay what the sender typed, masked (e.g. {@code SCB xxx-x-x2222-x}); for email transfers the
     *     email is shown only to the sender, who typed it
     * @param balanceAfter the viewer's own balance after this transfer
     */
    public record Receipt(
            UUID transferId,
            String reference,
            String status,
            Role viewerRole,
            BigDecimal amount,
            BigDecimal fee,
            String note,
            Instant createdAt,
            String senderName,
            String recipientName,
            String recipientDisplay,
            String recipientType,
            String recipientBankCode,
            BigDecimal balanceAfter) {}

    @Transactional(readOnly = true)
    public Receipt get(UUID viewerUserId, UUID transferId) {
        TransferReceiptRow row = transfers
                .find(transferId)
                .filter(r -> r.senderUserId().equals(viewerUserId)
                        || r.recipientUserId().equals(viewerUserId))
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_NOT_FOUND", "Transfer not found."));
        Role role = row.senderUserId().equals(viewerUserId) ? Role.SENDER : Role.RECIPIENT;
        UUID viewerWallet = role == Role.SENDER ? row.senderWalletId() : row.recipientWalletId();

        String display = row.recipientDisplay();
        if (display == null) {
            display = role == Role.SENDER ? row.recipientEmail() : "Your wallet";
        }
        String type = row.recipientType() != null ? row.recipientType() : "EMAIL";
        return new Receipt(
                row.transferId(),
                reference(row.transferId()),
                row.status(),
                role,
                row.amount(),
                BigDecimal.ZERO.setScale(2),
                row.note(),
                row.createdAt(),
                NameMasking.mask(row.senderName()),
                NameMasking.mask(row.recipientName()),
                display,
                type,
                row.recipientBankCode(),
                ledgerPosting
                        .findBalanceAfterTransfer(row.transferId(), viewerWallet)
                        .orElse(null));
    }

    /** Short human reference: the last 12 hex digits of the (time-ordered) transfer id. */
    static String reference(UUID transferId) {
        String hex = transferId.toString().replace("-", "");
        return hex.substring(hex.length() - 12).toUpperCase(Locale.ROOT);
    }
}
