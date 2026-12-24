package com.example.wallet.recipient.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.EncryptedColumns;
import com.example.wallet.shared.application.port.out.KeyRotation;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import java.util.List;
import org.springframework.stereotype.Component;

/** What has to move to a new encryption key in this module's tables. */
@Component
class RecipientEncryptedColumns implements EncryptedColumns {

    private final PersonalDataCipher cipher;

    RecipientEncryptedColumns(PersonalDataCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public KeyRotation cipher() {
        return cipher;
    }

    @Override
    public List<EncryptedColumn> columns() {
        return List.of(
                new EncryptedColumn("recipient.payment_aliases", "id", "alias_value"),
                new EncryptedColumn("recipient.saved_recipients", "id", "recipient_value"));
    }
}
