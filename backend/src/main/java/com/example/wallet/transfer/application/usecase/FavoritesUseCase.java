package com.example.wallet.transfer.application.usecase;

import com.example.wallet.recipient.application.usecase.RecipientDirectory;
import com.example.wallet.recipient.domain.exception.InvalidRecipientException;
import com.example.wallet.recipient.domain.exception.RecipientLimitException;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import com.example.wallet.transfer.application.port.out.FavoriteTransferRepository;
import com.example.wallet.transfer.application.port.out.TransferReceiptRepository;
import com.example.wallet.transfer.domain.model.FavoriteTransfer;
import com.example.wallet.transfer.domain.model.TransferReceiptRow;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Favorite transfers shown on the dashboard; each one opens the Transfer page pre-filled (a code is still needed). */
@Service
public class FavoritesUseCase {

    public static final int MAX_FAVORITES = 10;

    private final FavoriteTransferRepository favorites;
    private final TransferReceiptRepository transfers;
    private final RecipientDirectory recipientDirectory;

    public FavoritesUseCase(
            FavoriteTransferRepository favorites,
            TransferReceiptRepository transfers,
            RecipientDirectory recipientDirectory) {
        this.favorites = favorites;
        this.transfers = transfers;
        this.recipientDirectory = recipientDirectory;
    }

    @Transactional(readOnly = true)
    public List<FavoriteTransfer> list(UUID userId) {
        return favorites.findByOwner(userId);
    }

    /** Copies recipient, amount and note of a transfer the caller sent. */
    @Transactional
    public FavoriteTransfer addFromTransfer(UUID userId, UUID transferId, String rawNickname) {
        TransferReceiptRow row = transfers
                .find(transferId)
                .filter(r -> r.senderUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_NOT_FOUND", "Transfer not found."));
        if (favorites.countByOwner(userId) >= MAX_FAVORITES) {
            throw new RecipientLimitException(
                    "FAVORITE_LIMIT_REACHED", "You can keep at most " + MAX_FAVORITES + " favorites.");
        }
        RecipientRef recipient = row.recipientType() == null
                // Transfers made before recipients were recorded were addressed by email.
                ? RecipientRef.email(row.recipientEmail())
                : new RecipientRef(
                        RecipientRef.Type.valueOf(row.recipientType()), row.recipientBankCode(), row.recipientValue());
        String recipientName = NameMasking.mask(row.recipientName());
        String nickname = rawNickname == null || rawNickname.isBlank() ? recipientName : rawNickname.trim();
        if (nickname.length() > 60) {
            throw new InvalidRecipientException("Nickname is limited to 60 characters.");
        }
        return favorites.insert(userId, recipient, recipientName, row.amount(), row.note(), nickname);
    }

    @Transactional
    public void delete(UUID userId, UUID favoriteId) {
        if (!favorites.delete(userId, favoriteId)) {
            throw new ResourceNotFoundException("FAVORITE_NOT_FOUND", "Favorite not found.");
        }
    }

    public String display(RecipientRef ref) {
        return recipientDirectory.display(ref);
    }
}
