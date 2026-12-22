package com.example.wallet.transfer.application.usecase;

import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.transfer.application.port.out.TransferReceiptRepository;
import com.example.wallet.transfer.domain.model.TransferReceiptRow;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Finds a transfer together with the people on both sides of it. */
@Component
public class TransferParties {

    private final TransferReceiptRepository transfers;
    private final WalletAccounts walletAccounts;
    private final UserDirectory userDirectory;

    public TransferParties(
            TransferReceiptRepository transfers, WalletAccounts walletAccounts, UserDirectory userDirectory) {
        this.transfers = transfers;
        this.walletAccounts = walletAccounts;
        this.userDirectory = userDirectory;
    }

    public Optional<TransferReceiptRow> find(UUID transferId) {
        return transfers.find(transferId).map(transfer -> {
            UUID senderId = ownerOf(transfer.fromWalletId());
            UUID recipientId = ownerOf(transfer.toWalletId());
            Map<UUID, UserAccount> users = userDirectory.findByIds(List.of(senderId, recipientId));
            UserAccount sender = users.get(senderId);
            UserAccount recipient = users.get(recipientId);
            return new TransferReceiptRow(
                    transfer.transferId(),
                    transfer.status(),
                    transfer.amount(),
                    transfer.note(),
                    transfer.createdAt(),
                    senderId,
                    sender.fullName(),
                    transfer.fromWalletId(),
                    recipientId,
                    recipient.fullName(),
                    recipient.email(),
                    transfer.toWalletId(),
                    transfer.recipientDisplay(),
                    transfer.recipientType(),
                    transfer.recipientBankCode(),
                    transfer.recipientValue());
        });
    }

    /** Wallets are never deleted, and a foreign key guards every transfer's two wallets. */
    private UUID ownerOf(UUID walletId) {
        return walletAccounts.findById(walletId).orElseThrow().userId();
    }
}
