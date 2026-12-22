package com.example.wallet.transfer.application.port.out;

import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.transfer.domain.model.FavoriteTransfer;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface FavoriteTransferRepository {

    FavoriteTransfer insert(
            UUID ownerUserId,
            RecipientRef recipient,
            String recipientName,
            BigDecimal amount,
            String note,
            String nickname);

    List<FavoriteTransfer> findByOwner(UUID ownerUserId);

    int countByOwner(UUID ownerUserId);

    boolean delete(UUID ownerUserId, UUID id);
}
