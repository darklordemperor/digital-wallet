package com.example.wallet.payment.application.port.out;

import com.example.wallet.payment.domain.model.SavedCard;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedCardRepository {

    List<SavedCard> findByUserId(UUID userId);

    Optional<SavedCard> findByIdAndUserId(UUID id, UUID userId);

    int countByUserId(UUID userId);

    SavedCard insertOrFind(
            UUID userId,
            String cardToken,
            String brand,
            String last4,
            int expMonth,
            int expYear,
            String holderName,
            String nickname);

    boolean delete(UUID id, UUID userId);
}
