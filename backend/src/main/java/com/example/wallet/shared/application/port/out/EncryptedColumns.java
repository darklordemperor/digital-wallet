package com.example.wallet.shared.application.port.out;

import java.util.List;

/** Implemented by each module for the encrypted columns of its own tables. */
public interface EncryptedColumns {

    KeyRotation cipher();

    List<EncryptedColumn> columns();

    /** Names from the code, never from input. {@code id} is the table's UUID primary key. */
    record EncryptedColumn(String table, String id, String column) {}
}
