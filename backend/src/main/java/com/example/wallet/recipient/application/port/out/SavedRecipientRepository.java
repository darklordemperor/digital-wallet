package com.example.wallet.recipient.application.port.out;

import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.recipient.domain.model.SavedRecipient;
import java.util.List;
import java.util.UUID;

public interface SavedRecipientRepository {

    /** Inserts, or renames the existing entry for the same alias. */
    SavedRecipient upsert(UUID ownerUserId, RecipientRef ref, String nickname);

    List<SavedRecipient> findByOwner(UUID ownerUserId);

    /**
     * Owner's entries whose nickname contains {@code query} (case-insensitive) or whose number contains its
     * digits, optionally for one bank. Always scoped to {@code ownerUserId}: never a system-wide lookup.
     */
    List<SavedRecipient> search(UUID ownerUserId, String query, String bankCode, int limit);

    int countByOwner(UUID ownerUserId);

    boolean delete(UUID ownerUserId, UUID id);
}
