package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.shared.application.port.out.EncryptedColumns;
import com.example.wallet.shared.application.port.out.KeyRotation;
import java.util.List;
import org.springframework.stereotype.Component;

/** What has to move to a new encryption key in this module's tables. */
@Component
class IdentityEncryptedColumns implements EncryptedColumns {

    private final SecretCipher cipher;

    IdentityEncryptedColumns(SecretCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public KeyRotation cipher() {
        return cipher;
    }

    @Override
    public List<EncryptedColumn> columns() {
        return List.of(new EncryptedColumn("identity.user_totp", "user_id", "secret_ciphertext"));
    }
}
