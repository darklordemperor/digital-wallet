package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.EncryptedColumns;
import com.example.wallet.shared.application.port.out.KeyRotation;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.util.List;
import org.springframework.stereotype.Component;

/** What has to move to a new encryption key in this module's tables. */
@Component
class TransferEncryptedColumns implements EncryptedColumns {

    private final PersonalDataCipher cipher;

    TransferEncryptedColumns(PersonalDataCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public KeyRotation cipher() {
        return cipher;
    }

    @Override
    public List<EncryptedColumn> columns() {
        return List.of(
                new EncryptedColumn("transfer.transfers", "id", "recipient_value"),
                new EncryptedColumn("transfer.favorite_transfers", "id", "recipient_value"));
    }
}
