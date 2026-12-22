package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.FavoriteTransfer;
import com.example.wallet.recipient.domain.model.RecipientRef;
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
