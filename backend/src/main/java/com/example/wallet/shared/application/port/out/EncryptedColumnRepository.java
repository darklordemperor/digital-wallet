package com.example.wallet.shared.application.port.out;

import com.example.wallet.shared.application.port.out.EncryptedColumns.EncryptedColumn;
import java.util.Optional;
import java.util.UUID;

public interface EncryptedColumnRepository {

    /**
     * Moves the next values, in the order of their ids, to the current key in one transaction. Rows that another
     * transaction holds are left for the next run.
     *
     * @return the last id handled, or empty when there is nothing after {@code after}
     */
    Optional<UUID> reencryptAfter(UUID after, EncryptedColumn column, KeyRotation cipher, int limit);

    /** Values that do not use the current key yet. */
    long countOld(EncryptedColumn column, KeyRotation cipher);
}
