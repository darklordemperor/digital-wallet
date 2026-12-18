package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.RecipientRef;
import com.example.wallet.domain.model.SavedRecipient;
import java.util.List;
import java.util.UUID;

public interface SavedRecipientRepository {

    /** Inserts, or renames the existing entry for the same alias. */
    SavedRecipient upsert(UUID ownerUserId, RecipientRef ref, String nickname);

    List<SavedRecipient> findByOwner(UUID ownerUserId);

    int countByOwner(UUID ownerUserId);

    boolean delete(UUID ownerUserId, UUID id);
}
