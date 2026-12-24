package com.example.wallet.identity.adapter.out.security;

import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.shared.adapter.out.crypto.AesGcm;
import com.example.wallet.shared.adapter.out.crypto.EncryptionKeys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Encrypts TOTP secrets with {@link AesGcm}. The key comes from {@code wallet.mfa.encryption-key} (env
 * {@code TOTP_ENCRYPTION_KEY}, base64 of 32 bytes); the app refuses to start without a valid one. While it is being
 * replaced, {@code TOTP_OTHER_KEYS} has the other one.
 */
@Component
public class AesGcmSecretCipher implements SecretCipher {

    private final AesGcm aesGcm;

    public AesGcmSecretCipher(
            @Value("${wallet.mfa.encryption-key:}") String base64Key,
            @Value("${wallet.mfa.other-encryption-keys:}") String otherKeys) {
        this.aesGcm = new AesGcm(
                EncryptionKeys.aes(base64Key, "wallet.mfa.encryption-key (TOTP_ENCRYPTION_KEY)"),
                EncryptionKeys.aesList(otherKeys, "wallet.mfa.other-encryption-keys (TOTP_OTHER_KEYS)"));
    }

    @Override
    public String encrypt(byte[] plaintext) {
        return aesGcm.encrypt(plaintext);
    }

    @Override
    public byte[] decrypt(String stored) {
        return aesGcm.decrypt(stored);
    }

    @Override
    public boolean hasOtherKeys() {
        return aesGcm.hasOtherKeys();
    }

    @Override
    public String currentPrefix() {
        return aesGcm.currentPrefix();
    }
}
